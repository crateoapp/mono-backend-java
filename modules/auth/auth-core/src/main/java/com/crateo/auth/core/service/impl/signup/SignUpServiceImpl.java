package com.crateo.auth.core.service.impl.signup;

import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.signup.NewSignUp;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.signup.SignUpRecordService;
import com.crateo.auth.core.service.signup.SignUpService;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * The {@code SignUpService} implementation; its behaviour, constraints and method documentation live on the interface.
 */
@Service
public class SignUpServiceImpl implements SignUpService {

    private static final Logger log = LoggerFactory.getLogger(SignUpServiceImpl.class);

    private final RateLimitService rateLimitService;
    private final SignUpRecordService signUpRecordService;
    private final SecurityAuditService securityAuditService;
    private final PasswordEncoderService passwordEncoderService;
    private final VerificationResendService verificationResendService;

    /**
     * Creates the service.
     *
     * @param rateLimitService          limits sign-ups per client IP
     * @param signUpRecordService       writes the user and the sign-up
     * @param securityAuditService      the security audit log
     * @param passwordEncoderService    hashes passwords
     * @param verificationResendService emails the owner of an email that already has an account
     */
    public SignUpServiceImpl(
            RateLimitService rateLimitService,
            SignUpRecordService signUpRecordService,
            SecurityAuditService securityAuditService,
            PasswordEncoderService passwordEncoderService,
            VerificationResendService verificationResendService
    ) {
        this.rateLimitService = rateLimitService;
        this.signUpRecordService = signUpRecordService;
        this.securityAuditService = securityAuditService;
        this.passwordEncoderService = passwordEncoderService;
        this.verificationResendService = verificationResendService;
    }

    @Override
    public void signUp(SignUpReq request, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.SIGN_UP, clientIp);
        UserIdentity identity = UserIdentity.trimmed(request.firstName(), request.lastName(), request.otherNames(),
                Emails.normalize(request.email()));
        NewSignUp newSignUp = new NewSignUp(request.businessName().trim(), identity,
                passwordEncoderService.hash(request.password()));
        TenantContext.runAsSystem(() -> open(newSignUp, clientIp));
    }

    /**
     * Writes {@code newSignUp} and audits the outcome: {@code SUCCESS} with the new user, or {@code EMAIL_TAKEN} when
     * the email already had an account, whose owner is then sent an email about it
     * ({@code VerificationResendService.sendAfterSignUp}). A {@code DataIntegrityViolationException} can only come
     * from the unique email (every other key is a new UUIDv7), so it means a sign-up running at the same moment took
     * the email first. Runs in the caller's system scope.
     *
     * @param newSignUp the business name, identity and password hash
     * @param clientIp  the caller's IP address
     */
    private void open(NewSignUp newSignUp, String clientIp) {
        Optional<UUID> userId;
        try {
            userId = signUpRecordService.open(newSignUp);
        } catch (DataIntegrityViolationException e) {
            userId = Optional.empty();
        }
        userId.ifPresentOrElse(
                created -> audit(AuditOutcome.SUCCESS, created, clientIp),
                () -> {
                    log.info("Refused a sign-up: the email already has an account");
                    audit(AuditOutcome.EMAIL_TAKEN, null, clientIp);
                    verificationResendService.sendAfterSignUp(newSignUp.identity().email(), clientIp);
                });
    }

    /**
     * Writes one {@code SIGN_UP} audit entry, in the caller's system scope.
     *
     * @param outcome  how it ended
     * @param userId   the new user, when one was created
     * @param clientIp the caller's IP address
     */
    private void audit(AuditOutcome outcome, @Nullable UUID userId, String clientIp) {
        securityAuditService.audit(new AuditEntry(AuditAction.SIGN_UP, outcome, userId, null, clientIp));
    }
}
