package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.VERIFY_EMAIL_KEY_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.signup.VerifyEmailService;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.util.Sha256;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import java.time.Clock;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code VerifyEmailService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class VerifyEmailServiceImpl implements VerifyEmailService {

    private static final Logger log = LoggerFactory.getLogger(VerifyEmailServiceImpl.class);

    private final Clock clock;
    private final AppUserRepo appUserRepo;
    private final VerificationApi verificationApi;
    private final RateLimitService rateLimitService;
    private final SecurityAuditService securityAuditService;

    /**
     * Creates the service.
     *
     * @param clock                the clock that dates the verification
     * @param appUserRepo          marks the user verified
     * @param verificationApi      checks and uses the token
     * @param rateLimitService     limits requests per client IP
     * @param securityAuditService the security audit log
     */
    public VerifyEmailServiceImpl(
            Clock clock,
            AppUserRepo appUserRepo,
            VerificationApi verificationApi,
            RateLimitService rateLimitService,
            SecurityAuditService securityAuditService
    ) {
        this.clock = clock;
        this.appUserRepo = appUserRepo;
        this.verificationApi = verificationApi;
        this.rateLimitService = rateLimitService;
        this.securityAuditService = securityAuditService;
    }

    @Override
    public void verify(String token, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.EMAIL_VERIFY, clientIp);
        UUID userId = useToken(token, clientIp);
        TenantContext.runAsSystem(() -> {
            if (appUserRepo.markEmailVerified(userId, clock.instant()) == NO_ROWS_CHANGED) {
                log.info("User {} used a verification link again; the email was already verified", userId);
            }
            audit(AuditOutcome.SUCCESS, userId, clientIp);
        });
    }

    /**
     * Has VerificationModule check and use {@code token}, keyed by its SHA-256, and audits a refused token.
     *
     * @param token    the token from the link
     * @param clientIp the caller's IP address
     * @return the user whose email the token verifies
     * @throws CrateoException with {@code VERIFICATION_TOKEN_INVALID} when the token is refused
     */
    private UUID useToken(String token, String clientIp) {
        IdempotencyKey key = new IdempotencyKey(String.format(VERIFY_EMAIL_KEY_FORMAT, Sha256.hex(token)));
        try {
            return verificationApi.verifyEmail(new VerifyEmailCommand(key, token)).userId();
        } catch (CrateoException e) {
            if (e.errorCode() == VerificationErrorCode.TOKEN_INVALID) {
                TenantContext.runAsSystem(() -> audit(AuditOutcome.VERIFICATION_TOKEN_INVALID, null, clientIp));
            }
            throw e;
        }
    }

    /**
     * Writes one {@code VERIFY_EMAIL} audit entry, in the caller's system scope.
     *
     * @param outcome  how it ended
     * @param userId   the user, when the token was accepted
     * @param clientIp the caller's IP address
     */
    private void audit(AuditOutcome outcome, @Nullable UUID userId, String clientIp) {
        securityAuditService.audit(new AuditEntry(AuditAction.VERIFY_EMAIL, outcome, userId, null, clientIp));
    }
}
