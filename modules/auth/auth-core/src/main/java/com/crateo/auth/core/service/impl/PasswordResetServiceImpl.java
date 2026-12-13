package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.PasswordResetConstants.AUTH_VERSION_WRITE_TIMEOUT_MILLIS;
import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;

import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.AppUserModel;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.PasswordChange;
import com.crateo.auth.core.model.ResendSlot;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.PasswordEncoderService;
import com.crateo.auth.core.service.PasswordResetService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.auth.core.service.UserCredentialService;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.cache.CachingTemplateService;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.UsePasswordResetCommand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code PasswordResetService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetServiceImpl.class);
    private static final Duration AUTH_VERSION_WRITE_TIMEOUT = Duration.ofMillis(AUTH_VERSION_WRITE_TIMEOUT_MILLIS);

    private final Clock clock;
    private final AppUserRepo appUserRepo;
    private final AuthProperties properties;
    private final VerificationApi verificationApi;
    private final RateLimitService rateLimitService;
    private final SecurityAuditService securityAuditService;
    private final UserCredentialService userCredentialService;
    private final CachingTemplateService cachingTemplateService;
    private final PasswordEncoderService passwordEncoderService;
    private final VerificationEmailSender verificationEmailSender;

    /**
     * Creates the service.
     *
     * @param clock                   the clock that dates the next allowed email
     * @param appUserRepo             finds the user by email
     * @param properties              the access-token lifetime, for how long Redis keeps the authorization version
     * @param verificationApi         checks and uses the reset token
     * @param rateLimitService        the IP limits, the per-email cooldown and the sign-in failures
     * @param securityAuditService    the security audit log
     * @param userCredentialService   stores the new password and signs the user out
     * @param cachingTemplateService  holds the authorization version in Redis
     * @param passwordEncoderService  hashes the new password
     * @param verificationEmailSender sends the link in the background
     */
    public PasswordResetServiceImpl(
            Clock clock,
            AppUserRepo appUserRepo,
            AuthProperties properties,
            VerificationApi verificationApi,
            RateLimitService rateLimitService,
            SecurityAuditService securityAuditService,
            UserCredentialService userCredentialService,
            CachingTemplateService cachingTemplateService,
            PasswordEncoderService passwordEncoderService,
            VerificationEmailSender verificationEmailSender
    ) {
        this.clock = clock;
        this.appUserRepo = appUserRepo;
        this.properties = properties;
        this.verificationApi = verificationApi;
        this.rateLimitService = rateLimitService;
        this.securityAuditService = securityAuditService;
        this.userCredentialService = userCredentialService;
        this.cachingTemplateService = cachingTemplateService;
        this.passwordEncoderService = passwordEncoderService;
        this.verificationEmailSender = verificationEmailSender;
    }

    @Override
    public Instant requestReset(String email, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.PASSWORD_RESET, clientIp);
        String normalized = Emails.normalize(email);
        ResendSlot slot = rateLimitService.reserveResend(normalized);
        TenantContext.runAsSystem(() -> appUserRepo.findByEmail(normalized).ifPresentOrElse(
                user -> sendLink(user, normalized, slot, clientIp),
                () -> audit(AuditAction.REQUEST_PASSWORD_RESET, AuditOutcome.NO_ACCOUNT, null, clientIp)));
        return clock.instant().plus(slot.untilNext());
    }

    @Override
    public void confirmReset(String clientIp, String token, String newPassword) {
        rateLimitService.requireIpAllowed(RateLimitScope.PASSWORD_RESET_CONFIRM, clientIp);
        String passwordHash = passwordEncoderService.hash(newPassword);
        UUID userId = useToken(token, clientIp);
        PasswordChange change =
                TenantContext.callAsSystem(() -> userCredentialService.changePassword(userId, passwordHash));
        revokeAccessTokens(userId, change.authVersion());
        rateLimitService.clearFailures(change.email());
        TenantContext.runAsSystem(() -> audit(AuditAction.RESET_PASSWORD, AuditOutcome.SUCCESS, userId, clientIp));
    }

    /**
     * Sends {@code user} a reset link in the background when {@code slot} was free, and audits the outcome. Runs in
     * the caller's system scope.
     *
     * @param user     the user who owns the address
     * @param email    the normalised address
     * @param slot     the email's cooldown slot, already reserved
     * @param clientIp the caller's IP address
     */
    private void sendLink(AppUserModel user, String email, ResendSlot slot, String clientIp) {
        if (!slot.taken()) {
            audit(AuditAction.REQUEST_PASSWORD_RESET, AuditOutcome.RESEND_COOLDOWN, user.id(), clientIp);
            return;
        }
        verificationEmailSender.sendPasswordReset(user.id(), email, user.firstName());
        audit(AuditAction.REQUEST_PASSWORD_RESET, AuditOutcome.SUCCESS, user.id(), clientIp);
    }

    /**
     * Has VerificationModule check and use {@code token}, and audits a refused token. Not idempotent: a used token is
     * refused every time, so a link can never set the password twice.
     *
     * @param token    the token from the link
     * @param clientIp the caller's IP address
     * @return the user whose password the token resets
     * @throws CrateoException with {@code VERIFICATION_TOKEN_INVALID} when the token is refused
     */
    private UUID useToken(String token, String clientIp) {
        try {
            return verificationApi.usePasswordReset(new UsePasswordResetCommand(token)).userId();
        } catch (CrateoException e) {
            if (e.errorCode() == VerificationErrorCode.TOKEN_INVALID) {
                TenantContext.runAsSystem(() -> audit(AuditAction.RESET_PASSWORD,
                        AuditOutcome.VERIFICATION_TOKEN_INVALID, null, clientIp));
            }
            throw e;
        }
    }

    /**
     * Has Redis hold {@code authVersion} as {@code userId}'s authorization version for one access-token lifetime, so
     * every access token issued before is refused; after that, they have all expired. Only ever raises the stored
     * version, so a slower, older write can't undo a newer one. A failure is logged, not thrown: the password is
     * already changed.
     *
     * @param userId      the user
     * @param authVersion the version after the change
     */
    private void revokeAccessTokens(UUID userId, long authVersion) {
        String key = cachingTemplateService.getKey(String.format(AUTH_VERSION_KEY_FORMAT, userId));
        Duration ttl = properties.tokens().accessTtl();
        if (!cachingTemplateService.setIfGreater(authVersion, key, ttl, AUTH_VERSION_WRITE_TIMEOUT)) {
            log.warn("Could not store authorization version {} of user {}: older access tokens work until they expire",
                    authVersion, userId);
        }
    }

    /**
     * Writes one audit entry for {@code action}, in the caller's system scope; async for
     * {@code REQUEST_PASSWORD_RESET}.
     *
     * @param action   what was attempted
     * @param outcome  how it ended
     * @param userId   the user, when known
     * @param clientIp the caller's IP address
     */
    private void audit(AuditAction action, AuditOutcome outcome, @Nullable UUID userId, String clientIp) {
        boolean async = action == AuditAction.REQUEST_PASSWORD_RESET;
        securityAuditService.audit(new AuditEntry(action, outcome, userId, null, clientIp, async));
    }
}
