package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.constant.signup.SignUpConstants.OPEN_STATUSES;

import com.crateo.auth.core.component.AccountExistsEmailSender;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.security.ResendSlot;
import com.crateo.auth.core.model.session.SignInResult.EmailVerificationRequired;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code VerificationResendService} implementation; its behaviour, constraints and method documentation live on
 * the interface.
 */
@Service
public class VerificationResendServiceImpl implements VerificationResendService {

    private static final Logger log = LoggerFactory.getLogger(VerificationResendServiceImpl.class);

    private final Clock clock;
    private final SignUpRepo signUpRepo;
    private final AppUserRepo appUserRepo;
    private final RateLimitService rateLimitService;
    private final SecurityAuditService securityAuditService;
    private final VerificationEmailSender verificationEmailSender;
    private final AccountExistsEmailSender accountExistsEmailSender;

    /**
     * Creates the service.
     *
     * @param clock                    the clock that dates the next allowed resend
     * @param signUpRepo               tells whether the user's sign-up is still open
     * @param appUserRepo              finds the user by email
     * @param rateLimitService         the IP limit and the per-email cooldown
     * @param securityAuditService     the security audit log
     * @param verificationEmailSender  sends the link in the background
     * @param accountExistsEmailSender sends a verified user the {@code ACCOUNT_EXISTS} email in the background
     */
    public VerificationResendServiceImpl(
            Clock clock,
            SignUpRepo signUpRepo,
            AppUserRepo appUserRepo,
            RateLimitService rateLimitService,
            SecurityAuditService securityAuditService,
            VerificationEmailSender verificationEmailSender,
            AccountExistsEmailSender accountExistsEmailSender
    ) {
        this.clock = clock;
        this.signUpRepo = signUpRepo;
        this.appUserRepo = appUserRepo;
        this.rateLimitService = rateLimitService;
        this.securityAuditService = securityAuditService;
        this.verificationEmailSender = verificationEmailSender;
        this.accountExistsEmailSender = accountExistsEmailSender;
    }

    @Override
    public EmailVerificationRequired resendAfterSignIn(AppUserModel user, String email, String clientIp) {
        ResendSlot slot = rateLimitService.reserveResend(email);
        return TenantContext.callAsSystem(() -> sendLink(slot, clientIp, user,
                () -> verificationEmailSender.send(user.id(), email, user.firstName())));
    }

    @Override
    public void sendAfterSignUp(String email, String clientIp) {
        sendAccountEmail(email, clientIp,
                user -> verificationEmailSender.sendAccountExists(user.id(), email, user.firstName()));
    }

    @Override
    public Instant resend(String email, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.EMAIL_RESEND, clientIp);
        String normalized = Emails.normalize(email);
        return sendAccountEmail(normalized, clientIp,
                user -> verificationEmailSender.send(user.id(), normalized, user.firstName()));
    }

    /**
     * Takes {@code email}'s cooldown slot, then, in the system scope, sends its owner the email their account needs:
     * a link through {@code linkSender} when unverified ({@code sendLink}), the {@code ACCOUNT_EXISTS} email when
     * verified ({@code sendAccountExists}), nothing when the address has no account.
     *
     * @param email      the normalised address
     * @param clientIp   the caller's IP address
     * @param linkSender sends an unverified user their link
     * @return when the next email may be asked for
     */
    private Instant sendAccountEmail(String email, String clientIp, Consumer<AppUserModel> linkSender) {
        ResendSlot slot = rateLimitService.reserveResend(email);
        return TenantContext.callAsSystem(() -> appUserRepo.findByEmail(email)
                .map(user -> user.emailVerified()
                        ? sendAccountExists(user, email, slot, clientIp)
                        : sendLink(slot, clientIp, user, () -> linkSender.accept(user)).resendAvailableAt())
                .orElseGet(() -> {
                    audit(AuditOutcome.RESEND_NOT_NEEDED, null, clientIp);
                    return clock.instant().plus(slot.untilNext());
                }));
    }

    /**
     * Sends unverified {@code user} a new link through {@code linkSender} when the sign-up is not open and
     * {@code slot} was free, audits the outcome, and answers what a sign-in returns. The open sign-up is checked
     * first: its saga sends the first link whatever the slot says, so the answer is then always sent. Runs in the
     * caller's system scope.
     *
     * @param slot       the email's cooldown slot, already reserved
     * @param clientIp   the caller's IP address
     * @param user       the unverified user
     * @param linkSender sends the link in the background
     * @return whether a link is on its way, and when the next one may be asked for
     */
    private EmailVerificationRequired sendLink(
            ResendSlot slot,
            String clientIp,
            AppUserModel user,
            Runnable linkSender
    ) {
        Instant resendAvailableAt = clock.instant().plus(slot.untilNext());
        if (signUpRepo.existsOpenByUserId(user.id(), OPEN_STATUSES)) {
            log.info("Sent no new verification link to user {}: the sign-up is still open and sends the first one",
                    user.id());
            audit(AuditOutcome.RESEND_NOT_NEEDED, user.id(), clientIp);
            return new EmailVerificationRequired(true, resendAvailableAt);
        }
        if (!slot.taken()) {
            audit(AuditOutcome.RESEND_COOLDOWN, user.id(), clientIp);
            return new EmailVerificationRequired(false, resendAvailableAt);
        }
        linkSender.run();
        audit(AuditOutcome.SUCCESS, user.id(), clientIp);
        return new EmailVerificationRequired(true, resendAvailableAt);
    }

    /**
     * Sends verified {@code user} the {@code ACCOUNT_EXISTS} email when {@code slot} was free, and audits the outcome.
     * Runs in the caller's system scope.
     *
     * @param user     the verified user
     * @param email    the user's normalised address
     * @param slot     the email's cooldown slot, already reserved
     * @param clientIp the caller's IP address
     * @return when the next email may be asked for
     */
    private Instant sendAccountExists(AppUserModel user, String email, ResendSlot slot, String clientIp) {
        if (slot.taken()) {
            accountExistsEmailSender.send(user.id(), email, user.firstName());
            audit(AuditOutcome.ACCOUNT_EXISTS_SENT, user.id(), clientIp);
        } else {
            audit(AuditOutcome.RESEND_COOLDOWN, user.id(), clientIp);
        }
        return clock.instant().plus(slot.untilNext());
    }

    /**
     * Writes one async {@code RESEND_VERIFICATION} audit entry, in the caller's system scope.
     *
     * @param outcome  how it ended
     * @param userId   the user, when the email has an account
     * @param clientIp the caller's IP address
     */
    private void audit(AuditOutcome outcome, @Nullable UUID userId, String clientIp) {
        securityAuditService.audit(new AuditEntry(AuditAction.RESEND_VERIFICATION, outcome, userId, null, clientIp,
                true));
    }
}
