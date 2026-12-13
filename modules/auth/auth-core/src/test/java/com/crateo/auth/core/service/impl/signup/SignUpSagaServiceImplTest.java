package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.signup.SignUpConstants.FIRST_ATTEMPT;
import static com.crateo.auth.core.constant.signup.SignUpConstants.OPEN_STATUSES;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.signup.SignUpRecordService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.inventory.api.InventoryCommandApi;
import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;

/**
 * Unit tests for {@code SignUpSagaServiceImpl} with every collaborator mocked and the default saga settings: the
 * claim, each step's command and the scope it runs in, resuming from a later status, and what a failed or lost run
 * records.
 */
class SignUpSagaServiceImplTest {

    private static final int ONE_ROW = 1;
    private static final int SECOND_ATTEMPT = FIRST_ATTEMPT + 1;
    private static final String STEP_FAILED = "CustomerModule is down";

    private final AuthProperties.SignUpSaga settings = boundProperties(Map.of()).signUpSaga();
    private final AuthProperties properties = mock(AuthProperties.class);
    private final SignUpRepo signUpRepo = mock(SignUpRepo.class);
    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final InventoryCommandApi inventoryCommandApi = mock(InventoryCommandApi.class);
    private final SignUpRecordService signUpRecordService = mock(SignUpRecordService.class);

    private final UUID signUpId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final IdempotencyKey idempotencyKey = IdempotencyKey.of(signUpId);
    private final AppUser appUser = new AppUser(userId, NOW, identity(EMAIL), PASSWORD_HASH);

    private SignUpSagaServiceImpl signUpSagaService;

    /**
     * Builds the service with the default saga settings, and makes the sign-up's claim and every recorded step
     * succeed.
     */
    @BeforeEach
    void setUp() {
        when(properties.signUpSaga()).thenReturn(settings);
        signUpSagaService = new SignUpSagaServiceImpl(CLOCK, properties, signUpRepo, appUserRepo, customerApi,
                verificationApi, rateLimitService, membershipService, inventoryCommandApi, signUpRecordService);
        when(signUpRepo.claim(signUpId, NOW, NOW.plus(settings.lease()), OPEN_STATUSES)).thenReturn(ONE_ROW);
        when(signUpRecordService.advance(any(), any(), any())).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return invocation.getArgument(2);
        });
        when(signUpRecordService.createOwner(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.current()).isEqualTo(TenantId.of(businessId));
            return SignUpStatus.MEMBERSHIP_CREATED;
        });
        when(appUserRepo.findById(userId)).thenReturn(Optional.of(appUser));
    }

    /**
     * Verifies a sign-up that is not due (done, waiting, or held by another run) is neither read nor run.
     */
    @Test
    void doesNothingWhenNotClaimed() {
        when(signUpRepo.claim(any(), any(), any(), any())).thenReturn(NO_ROWS_CHANGED);

        signUpSagaService.resume(signUpId);

        verify(signUpRepo, never()).findById(any());
        verifyNoInteractions(customerApi, inventoryCommandApi, verificationApi, signUpRecordService);
    }

    /**
     * Verifies a sign-up that disappeared after its claim runs no step.
     */
    @Test
    void doesNothingWhenSignUpDisappeared() {
        when(signUpRepo.findById(signUpId)).thenReturn(Optional.empty());

        signUpSagaService.resume(signUpId);

        verifyNoInteractions(customerApi, inventoryCommandApi, verificationApi, signUpRecordService);
    }

    /**
     * Verifies a new sign-up runs every step in order, each keyed by the sign-up's ID: the business, the default
     * location, the Owner membership (then the owner's cached access is dropped), and the verification email (then
     * the email's resend cooldown is restarted), with no scope held while another module is called.
     */
    @Test
    void runsEveryStepInOrder() {
        SignUp signUp = claimed(SignUpStatus.USER_CREATED, FIRST_ATTEMPT);
        expectNoScopeOnOtherModules();
        InOrder inOrder = inOrder(customerApi, inventoryCommandApi, signUpRecordService, membershipService,
                verificationApi, rateLimitService);

        signUpSagaService.resume(signUpId);

        inOrder.verify(customerApi).createBusiness(
                new CreateBusinessCommand(idempotencyKey, businessId, BUSINESS_NAME, userId));
        inOrder.verify(signUpRecordService).advance(signUp, SignUpStatus.USER_CREATED, SignUpStatus.BUSINESS_CREATED);
        inOrder.verify(inventoryCommandApi).createDefaultLocation(
                new CreateDefaultLocationCommand(idempotencyKey, businessId, userId));
        inOrder.verify(signUpRecordService).advance(signUp, SignUpStatus.BUSINESS_CREATED,
                SignUpStatus.LOCATION_CREATED);
        inOrder.verify(signUpRecordService).createOwner(signUp);
        inOrder.verify(membershipService).evictAccess(userId);
        inOrder.verify(verificationApi).startEmailVerification(
                new StartEmailVerificationCommand(idempotencyKey, userId, EMAIL, FIRST_NAME));
        inOrder.verify(rateLimitService).restartResendCooldown(EMAIL);
        inOrder.verify(signUpRecordService).advance(signUp, SignUpStatus.MEMBERSHIP_CREATED, SignUpStatus.COMPLETED);
        verifyNoRetryRecorded();
    }

    /**
     * Verifies a sign-up that stopped after its default location starts at the Owner membership, without creating
     * the business or the location again.
     */
    @Test
    void resumesFromLastStepDone() {
        claimed(SignUpStatus.LOCATION_CREATED, SECOND_ATTEMPT);

        signUpSagaService.resume(signUpId);

        verifyNoInteractions(customerApi, inventoryCommandApi);
        verify(signUpRecordService).createOwner(any());
        verify(verificationApi).startEmailVerification(any());
        verifyNoRetryRecorded();
    }

    /**
     * Verifies a failed step makes the sign-up due again after the wait the retry delays give this attempt, and no
     * later step runs.
     */
    @Test
    void retriesAfterFailedStep() {
        claimed(SignUpStatus.USER_CREATED, SECOND_ATTEMPT);
        when(customerApi.createBusiness(any())).thenThrow(new IllegalStateException(STEP_FAILED));
        Instant nextAttemptAt = NOW.plus(settings.retryDelays().get(SECOND_ATTEMPT - FIRST_ATTEMPT));
        when(signUpRepo.markRetry(signUpId, NOW, SECOND_ATTEMPT, OPEN_STATUSES, nextAttemptAt)).thenReturn(ONE_ROW);

        signUpSagaService.resume(signUpId);

        verify(signUpRepo).markRetry(signUpId, NOW, SECOND_ATTEMPT, OPEN_STATUSES, nextAttemptAt);
        verify(signUpRepo, never()).markFailed(any(), any(), any(), anyInt(), any());
        verifyNoInteractions(inventoryCommandApi, signUpRecordService);
    }

    /**
     * Verifies a failure on the last attempt marks the sign-up {@code FAILED} instead of retrying.
     */
    @Test
    void failsForGoodOnLastAttempt() {
        claimed(SignUpStatus.USER_CREATED, settings.maxAttempts());
        when(customerApi.createBusiness(any())).thenThrow(new IllegalStateException(STEP_FAILED));
        when(signUpRepo.markFailed(signUpId, NOW, SignUpStatus.FAILED.name(), settings.maxAttempts(), OPEN_STATUSES))
                .thenReturn(ONE_ROW);

        signUpSagaService.resume(signUpId);

        verify(signUpRepo).markFailed(signUpId, NOW, SignUpStatus.FAILED.name(), settings.maxAttempts(),
                OPEN_STATUSES);
        verify(signUpRepo, never()).markRetry(any(), any(), anyInt(), any(), any());
    }

    /**
     * Verifies a run whose claim was lost before its retry was recorded leaves the other run's outcome alone and
     * throws nothing.
     */
    @Test
    void leavesRetryToTheRunHoldingTheClaim() {
        claimed(SignUpStatus.USER_CREATED, FIRST_ATTEMPT);
        doThrow(new IllegalStateException(STEP_FAILED)).when(signUpRecordService).advance(any(), any(), any());
        when(signUpRepo.markRetry(any(), any(), anyInt(), any(), any())).thenReturn(NO_ROWS_CHANGED);

        signUpSagaService.resume(signUpId);

        verify(signUpRepo).markRetry(any(), any(), anyInt(), any(), any());
        verifyNoInteractions(inventoryCommandApi);
    }

    /**
     * Verifies a run whose claim was lost before its last attempt's failure was recorded throws nothing and does not
     * retry.
     */
    @Test
    void leavesFailureToTheRunHoldingTheClaim() {
        claimed(SignUpStatus.USER_CREATED, settings.maxAttempts());
        when(customerApi.createBusiness(any())).thenThrow(new IllegalStateException(STEP_FAILED));
        when(signUpRepo.markFailed(any(), any(), any(), anyInt(), any())).thenReturn(NO_ROWS_CHANGED);

        signUpSagaService.resume(signUpId);

        verify(signUpRepo).markFailed(any(), any(), any(), anyInt(), any());
        verify(signUpRepo, never()).markRetry(any(), any(), anyInt(), any(), any());
    }

    /**
     * Verifies a failure to queue the first email fails the step before the cooldown is restarted, so the retry is
     * not held back by a cooldown for an email that never went out.
     */
    @Test
    void restartsNoCooldownWhenEmailFails() {
        claimed(SignUpStatus.MEMBERSHIP_CREATED, FIRST_ATTEMPT);
        when(verificationApi.startEmailVerification(any())).thenThrow(new IllegalStateException(STEP_FAILED));

        signUpSagaService.resume(signUpId);

        verifyNoInteractions(rateLimitService);
        verify(signUpRepo).markRetry(any(), any(), anyInt(), any(), any());
    }

    /**
     * Verifies a user who is gone when the verification email is due fails the step, which is retried, and no
     * cooldown is restarted for an email that never went out.
     */
    @Test
    void retriesWhenUserIsGone() {
        claimed(SignUpStatus.MEMBERSHIP_CREATED, FIRST_ATTEMPT);
        when(appUserRepo.findById(userId)).thenReturn(Optional.empty());

        signUpSagaService.resume(signUpId);

        verifyNoInteractions(verificationApi, rateLimitService);
        verify(signUpRepo).markRetry(any(), any(), anyInt(), any(), any());
    }

    /**
     * Verifies a sign-up read as {@code FAILED} after its claim (marked by a run whose claim had lapsed) has no step
     * left and is handed to the retry path, whose conditional update leaves it as it is.
     */
    @Test
    void treatsFailedSignUpAsNoStepLeft() {
        claimed(SignUpStatus.FAILED, FIRST_ATTEMPT);

        signUpSagaService.resume(signUpId);

        verifyNoInteractions(customerApi, inventoryCommandApi, verificationApi, signUpRecordService);
        verify(signUpRepo).markRetry(any(), any(), anyInt(), any(), any());
    }

    /**
     * Verifies a sign-up read as {@code COMPLETED} after its claim runs no step and records nothing.
     */
    @Test
    void runsNothingWhenAlreadyCompleted() {
        claimed(SignUpStatus.COMPLETED, FIRST_ATTEMPT);

        signUpSagaService.resume(signUpId);

        verifyNoInteractions(customerApi, inventoryCommandApi, verificationApi, signUpRecordService);
        verifyNoRetryRecorded();
    }

    /**
     * Verifies the claim and the read run in the system scope, and the scope is cleared afterwards.
     *
     * @param status the sign-up's status when read
     */
    @ParameterizedTest
    @EnumSource(value = SignUpStatus.class, names = {"USER_CREATED", "COMPLETED"})
    void claimsAndReadsAsSystem(SignUpStatus status) {
        claimed(status, FIRST_ATTEMPT);
        doAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return ONE_ROW;
        }).when(signUpRepo).claim(signUpId, NOW, NOW.plus(settings.lease()), OPEN_STATUSES);

        signUpSagaService.resume(signUpId);

        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Makes the sign-up's read after the claim return it at {@code status} on {@code attempt}, in the system scope.
     *
     * @param status  the last step done
     * @param attempt the run's attempt
     * @return the sign-up the read returns
     */
    private SignUp claimed(SignUpStatus status, int attempt) {
        SignUp signUp = mock(SignUp.class);
        when(signUp.getId()).thenReturn(signUpId);
        when(signUp.getUserId()).thenReturn(userId);
        when(signUp.getBusinessId()).thenReturn(businessId);
        when(signUp.getBusinessName()).thenReturn(BUSINESS_NAME);
        when(signUp.getStatus()).thenReturn(status);
        when(signUp.getAttempts()).thenReturn(attempt);
        when(signUpRepo.findById(signUpId)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.of(signUp);
        });
        return signUp;
    }

    /**
     * Makes each other module's call assert that no {@code TenantContext} scope is held.
     */
    private void expectNoScopeOnOtherModules() {
        when(customerApi.createBusiness(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEmpty();
            return null;
        });
        when(inventoryCommandApi.createDefaultLocation(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEmpty();
            return null;
        });
        when(verificationApi.startEmailVerification(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEmpty();
            return null;
        });
        when(membershipService.evictAccess(userId)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEmpty();
            return true;
        });
    }

    /**
     * Verifies the run recorded neither a retry nor a failure.
     */
    private void verifyNoRetryRecorded() {
        verify(signUpRepo, never()).markRetry(any(), any(), anyInt(), any(), any());
        verify(signUpRepo, never()).markFailed(any(), any(), any(), anyInt(), any());
    }
}
