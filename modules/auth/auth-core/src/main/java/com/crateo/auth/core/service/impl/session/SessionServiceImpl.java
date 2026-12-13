package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.constant.session.TokenConstants.DETAIL_INVALID_REFRESH_TOKEN;
import static com.crateo.auth.core.constant.session.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.IssuedTokens;
import com.crateo.auth.core.model.session.Rotation.Rejected;
import com.crateo.auth.core.model.session.Rotation.Rotated;
import com.crateo.auth.core.model.session.Rotation;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.session.AccessTokenService;
import com.crateo.auth.core.service.session.RefreshTokenService;
import com.crateo.auth.core.service.session.SessionService;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The {@code SessionService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 *
 * <p>A refresh reads the owner from the token's signed claims and the owner's access before the rotation's
 * transaction, so the access lookup (cache or MySQL) never runs while the token's row is locked.
 */
@Service
public class SessionServiceImpl implements SessionService {

    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;
    private final MembershipService membershipService;
    private final RateLimitService rateLimitService;
    private final SecurityAuditService securityAuditService;

    /**
     * Creates the service.
     *
     * @param rateLimitService     limits refresh and sign-out requests per client IP
     * @param membershipService    reads the access a refreshed session still has
     * @param accessTokenService   issues access tokens
     * @param refreshTokenService  issues, rotates and revokes refresh tokens
     * @param securityAuditService the security audit log
     */
    public SessionServiceImpl(
            RateLimitService rateLimitService,
            MembershipService membershipService,
            AccessTokenService accessTokenService,
            RefreshTokenService refreshTokenService,
            SecurityAuditService securityAuditService
    ) {
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
        this.membershipService = membershipService;
        this.rateLimitService = rateLimitService;
        this.securityAuditService = securityAuditService;
    }

    @Override
    public IssuedTokens start(SessionAccess access) {
        Supplier<IssuedToken> issue = () -> refreshTokenService.issue(access.userId(), access.tenantId());
        IssuedToken refresh = TenantContext.isSystem() || TenantContext.currentIfPresent().isPresent()
                ? issue.get()
                : TenantContext.callAsSystem(issue);
        return new IssuedTokens(access.tenantId(), accessTokenService.issue(access), refresh);
    }

    @Override
    public IssuedTokens refresh(@Nullable String token, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.REFRESH, clientIp);
        String wellFormed = wellFormed(token).orElseThrow(SessionServiceImpl::invalidRefreshToken);
        Rotation rotation = rotate(wellFormed);
        return switch (rotation) {
            case Rotated(IssuedToken refresh, SessionAccess access) ->
                    new IssuedTokens(access.tenantId(), accessTokenService.issue(access), refresh);
            case Rejected rejected -> throw rejectRefresh(rejected, clientIp);
        };
    }

    @Override
    public void signOut(@Nullable String token, String clientIp) {
        rateLimitService.requireIpAllowed(RateLimitScope.REFRESH, clientIp);
        Optional<String> wellFormed = wellFormed(token);
        Optional<TokenOwner> claimed = wellFormed.flatMap(refreshTokenService::owner);
        if (claimed.isEmpty()) {
            return;
        }
        Optional<TokenOwner> revoked = TenantContext.callAs(
                claimed.get().tenantId(), () -> refreshTokenService.revoke(wellFormed.get()));
        revoked.ifPresent(owner -> TenantContext.runAsSystem(
                () -> audit(AuditAction.SIGN_OUT, AuditOutcome.SUCCESS, owner, clientIp)));
    }

    /**
     * Rotates {@code token} in two steps, so the access lookup (cache or MySQL) stays out of the rotation's
     * transaction: reads the owner from the token's signed claims, refusing a token that isn't genuine as
     * {@code TOKEN_UNKNOWN} without touching the database, then reads the owner's current access in the system scope
     * (the access lookup loads every business of the user) and rotates under the row lock in the scope of the token's
     * {@code bid}, so Hibernate only finds the row when it belongs to that business.
     *
     * @param token the well-formed refresh token
     * @return the rotation's result
     */
    private Rotation rotate(String token) {
        Optional<TokenOwner> found = refreshTokenService.owner(token);
        if (found.isEmpty()) {
            return new Rejected(AuditOutcome.TOKEN_UNKNOWN, null);
        }
        TokenOwner owner = found.get();
        SessionAccess access = TenantContext.callAsSystem(
                () -> membershipService.sessionAccess(owner.userId(), owner.tenantId())).orElse(null);
        return TenantContext.callAs(owner.tenantId(), () -> refreshTokenService.rotate(token, access));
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
     * Writes one async audit entry for {@code owner}, or for an unknown user when there is none.
     *
     * @param action   what was attempted
     * @param outcome  how it ended
     * @param owner    who the token belonged to, when known
     * @param clientIp the caller's IP address
     */
    private void audit(AuditAction action, AuditOutcome outcome, @Nullable TokenOwner owner, String clientIp) {
        if (Objects.isNull(owner)) {
            securityAuditService.audit(new AuditEntry(action, outcome, null, null, clientIp, true));
            return;
        }
        securityAuditService.audit(new AuditEntry(action, outcome, owner.userId(), owner.tenantId().value(), clientIp,
                true));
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
