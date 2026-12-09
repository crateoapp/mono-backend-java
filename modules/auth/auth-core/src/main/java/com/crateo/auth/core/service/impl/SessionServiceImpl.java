package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.TokenConstants.DETAIL_INVALID_REFRESH_TOKEN;
import static com.crateo.auth.core.constant.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.IssuedTokens;
import com.crateo.auth.core.model.Rotation.Rejected;
import com.crateo.auth.core.model.Rotation.Rotated;
import com.crateo.auth.core.model.Rotation;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.model.TokenOwner;
import com.crateo.auth.core.service.AccessTokenService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.RefreshTokenService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.auth.core.service.SessionService;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Objects;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Starts, refreshes and ends signed-in sessions: an access token plus a refresh token per session. Runs the database
 * work in {@code TenantContext.callAsSystem}, since these requests carry no access token and so no tenant. Every
 * refusal and every sign-out is written to the security audit log; successful refreshes are not, to keep the log to
 * what an investigation needs.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code SessionService}.
 */
@Service
public class SessionServiceImpl implements SessionService {

    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;
    private final RateLimitService rateLimitService;
    private final SecurityAuditService securityAuditService;

    /**
     * Creates the service.
     *
     * @param accessTokenService   issues access tokens
     * @param refreshTokenService  issues, rotates and revokes refresh tokens
     * @param rateLimitService     limits refresh and sign-out requests per client IP
     * @param securityAuditService the security audit log
     */
    public SessionServiceImpl(AccessTokenService accessTokenService, RefreshTokenService refreshTokenService,
                              RateLimitService rateLimitService, SecurityAuditService securityAuditService) {
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
        this.rateLimitService = rateLimitService;
        this.securityAuditService = securityAuditService;
    }

    @Override
    public IssuedTokens start(SessionAccess access) {
        IssuedToken refresh = TenantContext.callAsSystem(
                () -> refreshTokenService.issue(access.userId(), access.businessId()));
        return new IssuedTokens(access.businessId(), accessTokenService.issue(access), refresh);
    }

    @Override
    public IssuedTokens refresh(@Nullable String token, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.REFRESH, clientIp);
        String wellFormed = wellFormed(token).orElseThrow(SessionServiceImpl::invalidRefreshToken);
        Rotation rotation = TenantContext.callAsSystem(() -> refreshTokenService.rotate(wellFormed));
        return switch (rotation) {
            case Rotated(IssuedToken refresh, SessionAccess access) ->
                    new IssuedTokens(access.businessId(), accessTokenService.issue(access), refresh);
            case Rejected rejected -> throw rejectRefresh(rejected, clientIp);
        };
    }

    @Override
    public void signOut(@Nullable String token, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.REFRESH, clientIp);
        Optional<String> wellFormed = wellFormed(token);
        if (wellFormed.isEmpty()) {
            return;
        }
        TenantContext.runAsSystem(() -> refreshTokenService.revoke(wellFormed.get())
                .ifPresent(owner -> audit(AuditAction.SIGN_OUT, AuditOutcome.SUCCESS, owner, clientIp)));
    }

    /**
     * Returns {@code token} when it could be a refresh token: not blank and no longer than one can be.
     *
     * @param token the token, if any
     * @return the token, or empty when it is missing or malformed
     */
    private static Optional<String> wellFormed(@Nullable String token) {
        if (StringUtils.isBlank(token) || token.length() > MAX_REFRESH_TOKEN_LENGTH) {
            return Optional.empty();
        }
        return Optional.of(token);
    }

    /**
     * Audits a refused refresh and returns the error to throw.
     *
     * @param rejected the refusal
     * @param clientIp the caller's IP address
     * @return {@code AUTH_INVALID_REFRESH_TOKEN}
     */
    private CrateoException rejectRefresh(Rejected rejected, String clientIp) {
        TenantContext.runAsSystem(() -> audit(AuditAction.REFRESH, rejected.outcome(), rejected.owner(), clientIp));
        return invalidRefreshToken();
    }

    /**
     * Writes one audit entry for {@code owner}, or for an unknown user when there is none. Runs in the caller's
     * system scope.
     *
     * @param action   what was attempted
     * @param outcome  how it ended
     * @param owner    who the token belonged to, when known
     * @param clientIp the caller's IP address
     */
    private void audit(AuditAction action, AuditOutcome outcome, @Nullable TokenOwner owner, String clientIp) {
        if (Objects.isNull(owner)) {
            securityAuditService.audit(new AuditEntry(action, outcome, null, null, clientIp));
            return;
        }
        securityAuditService.audit(new AuditEntry(action, outcome, owner.userId(), owner.businessId(), clientIp));
    }

    /**
     * Returns the error for a refresh token that cannot be used. The detail is the same whatever the reason, so a
     * caller learns nothing about the token.
     *
     * @return {@code AUTH_INVALID_REFRESH_TOKEN}
     */
    private static CrateoException invalidRefreshToken() {
        return new CrateoException(AuthErrorCode.INVALID_REFRESH_TOKEN, DETAIL_INVALID_REFRESH_TOKEN);
    }
}
