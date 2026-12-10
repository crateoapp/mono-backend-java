package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.constant.TokenConstants.DETAIL_INVALID_REFRESH_TOKEN;
import static com.crateo.auth.core.constant.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.IssuedTokens;
import com.crateo.auth.core.model.Rotation.Rejected;
import com.crateo.auth.core.model.Rotation.Rotated;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.model.TokenOwner;
import com.crateo.auth.core.service.AccessTokenService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.RefreshTokenService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code SessionServiceImpl} with its collaborators mocked: starting a session, refreshing it (and
 * auditing each refusal with the token's owner), and signing out.
 */
class SessionServiceImplTest {

    private static final String TOKEN = "refresh-token";
    private static final String NEXT_TOKEN = "next-refresh-token";
    private static final String ACCESS_TOKEN = "access-token";
    private static final String TOKEN_CHARACTER = "a";
    private static final String TOO_LONG_TOKEN = TOKEN_CHARACTER.repeat(MAX_REFRESH_TOKEN_LENGTH + 1);

    private final AccessTokenService accessTokenService = mock(AccessTokenService.class);
    private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final SessionServiceImpl sessionService = new SessionServiceImpl(accessTokenService, refreshTokenService,
            rateLimitService, securityAuditService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final TenantId tenantId = TenantId.of(businessId);
    private final TokenOwner owner = new TokenOwner(userId, tenantId);
    private final SessionAccess access =
            new SessionAccess(userId, tenantId, Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION);
    private final IssuedToken accessToken = new IssuedToken(ACCESS_TOKEN, NOW.plus(ACCESS_TTL));
    private final IssuedToken refreshToken = new IssuedToken(NEXT_TOKEN, NOW.plus(REFRESH_TTL));

    /**
     * Verifies {@code start} issues both tokens for the session's tenant.
     */
    @Test
    void startIssuesBothTokens() {
        when(refreshTokenService.issue(userId, tenantId)).thenReturn(refreshToken);
        when(accessTokenService.issue(access)).thenReturn(accessToken);

        assertThat(sessionService.start(access)).isEqualTo(new IssuedTokens(tenantId, accessToken, refreshToken));
    }

    /**
     * Verifies {@code refresh} exchanges a valid token for a new access token and the next refresh token.
     */
    @Test
    void refreshIssuesTokensForRotation() {
        when(refreshTokenService.rotate(TOKEN)).thenReturn(new Rotated(refreshToken, access));
        when(accessTokenService.issue(access)).thenReturn(accessToken);

        IssuedTokens tokens = sessionService.refresh(TOKEN, CLIENT_IP);

        assertThat(tokens).isEqualTo(new IssuedTokens(tenantId, accessToken, refreshToken));
        verify(rateLimitService).requireIpAllowed(RateLimitScope.REFRESH, CLIENT_IP);
        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies a missing, empty or blank token is refused without being looked up.
     *
     * @param token the malformed token
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void refreshRefusesMalformedToken(String token) {
        assertInvalidRefresh(token);
        verifyNoInteractions(refreshTokenService, securityAuditService);
    }

    /**
     * Verifies a token longer than any refresh token is refused without being looked up.
     */
    @Test
    void refreshRefusesTooLongToken() {
        assertInvalidRefresh(TOO_LONG_TOKEN);
        verifyNoInteractions(refreshTokenService);
    }

    /**
     * Verifies a refused rotation of a known token is audited with its owner and business.
     */
    @Test
    void refreshAuditsRefusalWithOwner() {
        when(refreshTokenService.rotate(TOKEN)).thenReturn(new Rejected(AuditOutcome.TOKEN_REUSED, owner));

        assertInvalidRefresh(TOKEN);
        verify(securityAuditService).audit(
                new AuditEntry(AuditAction.REFRESH, AuditOutcome.TOKEN_REUSED, userId, businessId, CLIENT_IP));
    }

    /**
     * Verifies a refused rotation of an unknown token is audited without a user or business.
     */
    @Test
    void refreshAuditsRefusalWithoutOwner() {
        when(refreshTokenService.rotate(TOKEN)).thenReturn(new Rejected(AuditOutcome.TOKEN_UNKNOWN, null));

        assertInvalidRefresh(TOKEN);
        verify(securityAuditService)
                .audit(new AuditEntry(AuditAction.REFRESH, AuditOutcome.TOKEN_UNKNOWN, null, null, CLIENT_IP));
    }

    /**
     * Verifies signing out revokes the token's family and audits it with the owner.
     */
    @Test
    void signOutRevokesAndAudits() {
        when(refreshTokenService.revoke(TOKEN)).thenReturn(Optional.of(owner));

        sessionService.signOut(TOKEN, CLIENT_IP);

        verify(securityAuditService).audit(
                new AuditEntry(AuditAction.SIGN_OUT, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP));
    }

    /**
     * Verifies signing out with an unknown token succeeds quietly, with nothing audited.
     */
    @Test
    void signOutWithUnknownTokenAuditsNothing() {
        when(refreshTokenService.revoke(TOKEN)).thenReturn(Optional.empty());

        sessionService.signOut(TOKEN, CLIENT_IP);

        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies signing out without a token does nothing past the rate limit.
     */
    @Test
    void signOutWithoutTokenDoesNothing() {
        sessionService.signOut(null, CLIENT_IP);

        verify(rateLimitService).requireIpAllowed(RateLimitScope.REFRESH, CLIENT_IP);
        verify(refreshTokenService, never()).revoke(anyString());
        verify(securityAuditService, never()).audit(any());
    }

    /**
     * Asserts {@code refresh} with {@code token} fails with {@code AUTH_INVALID_REFRESH_TOKEN}.
     *
     * @param token the token sent
     */
    private void assertInvalidRefresh(String token) {
        assertCrateoFailure(() -> sessionService.refresh(token, CLIENT_IP), AuthErrorCode.INVALID_REFRESH_TOKEN,
                DETAIL_INVALID_REFRESH_TOKEN);
        verifyNoInteractions(accessTokenService);
    }
}
