package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.constant.signup.SignUpConstants.FIRST_ATTEMPT;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MSG_SIGN_UP_NOT_OPEN;
import static com.crateo.auth.core.constant.signup.SignUpConstants.OPEN_STATUSES;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.signup.SignUpRecordService;
import com.crateo.auth.core.service.signup.SignUpSagaService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.inventory.api.InventoryCommandApi;
import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code SignUpSagaService} implementation; its behaviour, constraints and method documentation live on the
 * interface. Every step's call to another module carries the sign-up's ID as its idempotency key. The
 * {@code crateo_auth} reads and writes run in the system scope ({@code sign_up} and {@code app_user} have no tenant),
 * each in its own short call, so no scope is held while another module sets its own.
 */
@Service
public class SignUpSagaServiceImpl implements SignUpSagaService {

    private static final Logger log = LoggerFactory.getLogger(SignUpSagaServiceImpl.class);

    private final Clock clock;
    private final SignUpRepo signUpRepo;
    private final AppUserRepo appUserRepo;
    private final CustomerApi customerApi;
    private final VerificationApi verificationApi;
    private final RateLimitService rateLimitService;
    private final MembershipService membershipService;
    private final InventoryCommandApi inventoryCommandApi;
    private final SignUpRecordService signUpRecordService;
    private final AuthProperties.SignUpSaga settings;

    /**
     * Creates the service.
     *
     * @param clock               the clock that decides claims and retries
     * @param properties          the auth settings, for the lease and the retry delays
     * @param signUpRepo          claims sign-ups and records their progress
     * @param appUserRepo         reads the new user for the verification email
     * @param customerApi         creates the business
     * @param verificationApi     emails the verification link
     * @param rateLimitService    restarts the email's resend cooldown when the first link is sent
     * @param membershipService   drops the new owner's cached access
     * @param inventoryCommandApi creates the default location
     * @param signUpRecordService creates the Owner membership and records each step
     */
    public SignUpSagaServiceImpl(
            Clock clock,
            AuthProperties properties,
            SignUpRepo signUpRepo,
            AppUserRepo appUserRepo,
            CustomerApi customerApi,
            VerificationApi verificationApi,
            RateLimitService rateLimitService,
            MembershipService membershipService,
            InventoryCommandApi inventoryCommandApi,
            SignUpRecordService signUpRecordService
    ) {
        this.clock = clock;
        this.signUpRepo = signUpRepo;
        this.appUserRepo = appUserRepo;
        this.customerApi = customerApi;
        this.verificationApi = verificationApi;
        this.rateLimitService = rateLimitService;
        this.membershipService = membershipService;
        this.inventoryCommandApi = inventoryCommandApi;
        this.signUpRecordService = signUpRecordService;
        this.settings = properties.signUpSaga();
    }

    @Override
    public void resume(UUID signUpId) {
        Instant now = clock.instant();
        int claimed = TenantContext.callAsSystem(() ->
                signUpRepo.claim(signUpId, now, now.plus(settings.lease()), OPEN_STATUSES));
        if (claimed == NO_ROWS_CHANGED) {
            log.debug("Sign-up {} is not due: already done, waiting, or claimed by another run", signUpId);
            return;
        }
        TenantContext.callAsSystem(() -> signUpRepo.findById(signUpId)).ifPresentOrElse(this::run,
                () -> log.warn("Sign-up {} disappeared after it was claimed", signUpId));
    }

    /**
     * Runs the claimed {@code signUp}'s steps from its status until {@code COMPLETED}. A failed step, or a claim lost
     * to another run, ends the run; {@code retryOrFail} then decides when it is tried again. A
     * {@code RuntimeException} is caught whatever its kind: any step may fail in ways a later attempt can get past
     * (another module down, a timeout), and the sign-up must stay due rather than stall.
     *
     * @param signUp the claimed sign-up, as read after the claim
     */
    private void run(SignUp signUp) {
        SignUpStatus status = signUp.getStatus();
        try {
            while (status != SignUpStatus.COMPLETED) {
                status = step(signUp, status);
            }
            log.info("Completed sign-up {} of business {} ({}) on attempt {}", signUp.getId(), signUp.getBusinessId(),
                    signUp.getBusinessName(), signUp.getAttempts());
        } catch (RuntimeException e) {
            retryOrFail(signUp, status, e);
        }
    }

    /**
     * Runs the step that follows {@code status} and records it.
     *
     * @param signUp the claimed sign-up
     * @param status the last step done
     * @return the status after this step
     * @throws IllegalStateException when the claim was lost, or {@code status} has no step left
     */
    private SignUpStatus step(SignUp signUp, SignUpStatus status) {
        return switch (status) {
            case USER_CREATED -> createBusiness(signUp);
            case BUSINESS_CREATED -> createDefaultLocation(signUp);
            case LOCATION_CREATED -> createOwner(signUp);
            case MEMBERSHIP_CREATED -> startEmailVerification(signUp);
            case COMPLETED, FAILED -> throw new IllegalStateException(
                    String.format(MSG_SIGN_UP_NOT_OPEN, signUp.getId(), status));
        };
    }

    /**
     * Has CustomerModule create the business under the ID the sign-up chose, then records {@code BUSINESS_CREATED}.
     *
     * @param signUp the claimed sign-up
     * @return {@code BUSINESS_CREATED}
     * @throws IllegalStateException when the claim was lost
     */
    private SignUpStatus createBusiness(SignUp signUp) {
        customerApi.createBusiness(new CreateBusinessCommand(IdempotencyKey.of(signUp.getId()),
                signUp.getBusinessId(), signUp.getBusinessName(), signUp.getUserId()));
        return TenantContext.callAsSystem(() ->
                signUpRecordService.advance(signUp, SignUpStatus.USER_CREATED, SignUpStatus.BUSINESS_CREATED));
    }

    /**
     * Has InventoryModule create the business's default location, then records {@code LOCATION_CREATED}.
     *
     * @param signUp the claimed sign-up
     * @return {@code LOCATION_CREATED}
     * @throws IllegalStateException when the claim was lost
     */
    private SignUpStatus createDefaultLocation(SignUp signUp) {
        inventoryCommandApi.createDefaultLocation(new CreateDefaultLocationCommand(IdempotencyKey.of(signUp.getId()),
                signUp.getBusinessId(), signUp.getUserId()));
        return TenantContext.callAsSystem(() ->
                signUpRecordService.advance(signUp, SignUpStatus.BUSINESS_CREATED, SignUpStatus.LOCATION_CREATED));
    }

    /**
     * Creates the Owner membership in the business's scope, which records {@code MEMBERSHIP_CREATED} in the same
     * transaction, then drops the owner's cached access.
     *
     * @param signUp the claimed sign-up
     * @return {@code MEMBERSHIP_CREATED}
     * @throws IllegalStateException when the claim was lost
     */
    private SignUpStatus createOwner(SignUp signUp) {
        SignUpStatus membershipCreated = TenantContext.callAs(TenantId.of(signUp.getBusinessId()),
                () -> signUpRecordService.createOwner(signUp));
        membershipService.evictAccess(signUp.getUserId());
        return membershipCreated;
    }

    /**
     * Has VerificationModule email the owner the verification link, then restarts the email's resend cooldown, so the
     * first resend waits a full cooldown after this email even when one was asked for while the sign-up was open;
     * then records {@code COMPLETED}. A repeat of this step sends nothing again, and only restarts the cooldown.
     *
     * @param signUp the claimed sign-up
     * @return {@code COMPLETED}
     * @throws java.util.NoSuchElementException when the user is gone
     * @throws IllegalStateException            when the claim was lost
     */
    private SignUpStatus startEmailVerification(SignUp signUp) {
        AppUser appUser = TenantContext.callAsSystem(() -> appUserRepo.findById(signUp.getUserId())).orElseThrow();
        verificationApi.startEmailVerification(new StartEmailVerificationCommand(IdempotencyKey.of(signUp.getId()),
                appUser.getId(), appUser.getEmail(), appUser.getFirstName()));
        rateLimitService.restartResendCooldown(appUser.getEmail());
        return TenantContext.callAsSystem(() ->
                signUpRecordService.advance(signUp, SignUpStatus.MEMBERSHIP_CREATED, SignUpStatus.COMPLETED));
    }

    /**
     * Makes {@code signUp} due again after the wait {@code retryDelays} gives this attempt; on the last attempt, marks
     * it {@code FAILED} instead and logs an error. Either update is conditional on this run's attempt, so when another
     * run has claimed the sign-up since, its outcome stands and only the lost claim is logged. The failure is logged
     * with its stack trace: the saga's own commands mask personal data in their text.
     *
     * @param signUp the claimed sign-up
     * @param status the last step done before the failure
     * @param e      the failure
     */
    private void retryOrFail(SignUp signUp, SignUpStatus status, RuntimeException e) {
        int attempt = signUp.getAttempts();
        Instant now = clock.instant();
        if (attempt >= settings.maxAttempts()) {
            int changed = TenantContext.callAsSystem(() -> signUpRepo.markFailed(signUp.getId(), now,
                    SignUpStatus.FAILED.name(), attempt, OPEN_STATUSES));
            if (changed != NO_ROWS_CHANGED) {
                log.error("Sign-up {} failed for good after {} on attempt {}", signUp.getId(), status, attempt, e);
                return;
            }
        } else {
            Instant nextAttemptAt = now.plus(settings.retryDelays().get(attempt - FIRST_ATTEMPT));
            int changed = TenantContext.callAsSystem(() -> signUpRepo.markRetry(signUp.getId(), now, attempt,
                    OPEN_STATUSES, nextAttemptAt));
            if (changed != NO_ROWS_CHANGED) {
                log.warn("Sign-up {} stopped after {} on attempt {}; retrying at {}", signUp.getId(), status, attempt,
                        nextAttemptAt, e);
                return;
            }
        }
        log.warn("Sign-up {} lost its claim before attempt {} was recorded", signUp.getId(), attempt, e);
    }
}
