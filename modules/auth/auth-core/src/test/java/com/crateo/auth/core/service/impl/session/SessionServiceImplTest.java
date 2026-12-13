package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.session.TokenConstants.DETAIL_INVALID_REFRESH_TOKEN;
import static com.crateo.auth.core.constant.session.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.IssuedTokens;
import com.crateo.auth.core.model.session.Rotation.Rejected;
import com.crateo.auth.core.model.session.Rotation.Rotated;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.session.AccessTokenService;
import com.crateo.auth.core.service.session.RefreshTokenService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.stubbing.Answer;

/**
 * Unit tests for {@code SessionServiceImpl} with its collaborators mocked: starting a session (in the caller's scope,
 * or the system scope when there is none), refreshing it (owner from the token, access read in the system scope,
 * rotation in the token's tenant scope, each refusal audited with the token's owner), and signing out (revocation in
 * the token's tenant scope, a token that isn't genuine ignored). Each stub checks the scope it runs in.
 */
class SessionServiceImplTest {

    private static final String TOKEN = "refresh-token";
    private static final String NEXT_TOKEN = "next-refresh-token";
    private static final String ACCESS_TOKEN = "access-token";
    private static final String TOKEN_CHARACTER = "a";
    private static final String TOO_LONG_TOKEN = TOKEN_CHARACTER.repeat(MAX_REFRESH_TOKEN_LENGTH + 1);

    private final AccessTokenService accessTokenService = mock(AccessTokenService.class);
    private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final SessionServiceImpl sessionService = new SessionServiceImpl(rateLimitService, membershipService,
            accessTokenService, refreshTokenService, securityAuditService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final TenantId tenantId = TenantId.of(businessId);
    private final TokenOwner owner = new TokenOwner(userId, tenantId);
    private final SessionAccess access =
            new SessionAccess(userId, tenantId, Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, identity());
    private final IssuedToken accessToken = new IssuedToken(ACCESS_TOKEN, NOW.plus(ACCESS_TTL));
    private final IssuedToken refreshToken = new IssuedToken(NEXT_TOKEN, NOW.plus(REFRESH_TTL));

    /**
     * Verifies no test leaves a tenant scope behind on the thread.
     */
    @AfterEach
    void scopeIsCleared() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code start} with no scope issues the refresh token in the system scope, and both tokens for the
     * session's tenant.
     */
    @Test
    void startWithoutScopeIssuesInSystemScope() {
        when(refreshTokenService.issue(userId, tenantId)).thenAnswer(inSystemScope(refreshToken));
        when(accessTokenService.issue(access)).thenReturn(accessToken);

        assertThat(sessionService.start(access)).isEqualTo(new IssuedTokens(tenantId, accessToken, refreshToken));
    }

    /**
     * Verifies {@code start} called in the system scope issues the refresh token in that same scope.
     */
    @Test
    void startJoinsSystemScope() {
        when(refreshTokenService.issue(userId, tenantId)).thenAnswer(inSystemScope(refreshToken));
        when(accessTokenService.issue(access)).thenReturn(accessToken);

        IssuedTokens tokens = TenantContext.callAsSystem(() -> sessionService.start(access));

        assertThat(tokens).isEqualTo(new IssuedTokens(tenantId, accessToken, refreshToken));
    }

    /**
     * Verifies {@code start} called in the session's tenant scope issues the refresh token in that scope, instead of
     * failing on a switch to the system scope.
     */
    @Test
    void startRunsInCallersTenantScope() {
        when(refreshTokenService.issue(userId, tenantId)).thenAnswer(inTenantScope(refreshToken));
        when(accessTokenService.issue(access)).thenReturn(accessToken);

        IssuedTokens tokens = TenantContext.callAs(tenantId, () -> sessionService.start(access));

        assertThat(tokens).isEqualTo(new IssuedTokens(tenantId, accessToken, refreshToken));
    }

    /**
     * Verifies {@code refresh} reads the owner from the token, the access in the system scope, rotates in the
     * token's tenant scope, and returns a new access token with the next refresh token, auditing nothing.
     */
    @Test
    void refreshIssuesTokensForRotation() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.of(owner));
        when(membershipService.sessionAccess(userId, tenantId)).thenAnswer(inSystemScope(Optional.of(access)));
        when(refreshTokenService.rotate(TOKEN, access)).thenAnswer(inTenantScope(new Rotated(refreshToken, access)));
        when(accessTokenService.issue(access)).thenReturn(accessToken);

        IssuedTokens tokens = sessionService.refresh(TOKEN, CLIENT_IP);

        assertThat(tokens).isEqualTo(new IssuedTokens(tenantId, accessToken, refreshToken));
        verify(rateLimitService).requireIpAllowed(RateLimitScope.REFRESH, CLIENT_IP);
        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies a missing, empty or blank token is refused without being read or looked up.
     *
     * @param token the malformed token
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void refreshRefusesMalformedToken(String token) {
        assertInvalidRefresh(token);
        verifyNoInteractions(refreshTokenService, membershipService, securityAuditService);
    }

    /**
     * Verifies a token longer than any refresh token is refused without being read or looked up.
     */
    @Test
    void refreshRefusesTooLongToken() {
        assertInvalidRefresh(TOO_LONG_TOKEN);
        verifyNoInteractions(refreshTokenService, membershipService);
    }

    /**
     * Verifies a token that isn't a genuine refresh token is refused as {@code TOKEN_UNKNOWN} and audited without a
     * user or business, with no access lookup and no rotation.
     */
    @Test
    void refreshRefusesTokenWithoutOwner() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.empty());
        doAnswer(inSystemScope(null)).when(securityAuditService).audit(any());

        assertInvalidRefresh(TOKEN);
        verify(securityAuditService)
                .audit(new AuditEntry(AuditAction.REFRESH, AuditOutcome.TOKEN_UNKNOWN, null, null, CLIENT_IP, true));
        verifyNoInteractions(membershipService);
        verify(refreshTokenService, never()).rotate(anyString(), any());
    }

    /**
     * Verifies an owner with no access left is rotated with a {@code null} access, and the refusal audited with the
     * owner.
     */
    @Test
    void refreshPassesNoAccessToRotation() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.of(owner));
        when(membershipService.sessionAccess(userId, tenantId)).thenReturn(Optional.empty());
        when(refreshTokenService.rotate(TOKEN, null))
                .thenAnswer(inTenantScope(new Rejected(AuditOutcome.NO_ACTIVE_MEMBERSHIP, owner)));

        assertInvalidRefresh(TOKEN);
        verify(securityAuditService).audit(new AuditEntry(AuditAction.REFRESH, AuditOutcome.NO_ACTIVE_MEMBERSHIP,
                userId, businessId, CLIENT_IP, true));
    }

    /**
     * Verifies a refused rotation of a known token is audited, in the system scope, with its owner and business.
     */
    @Test
    void refreshAuditsRefusalWithOwner() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.of(owner));
        when(membershipService.sessionAccess(userId, tenantId)).thenReturn(Optional.of(access));
        when(refreshTokenService.rotate(TOKEN, access)).thenReturn(new Rejected(AuditOutcome.TOKEN_REUSED, owner));
        doAnswer(inSystemScope(null)).when(securityAuditService).audit(any());

        assertInvalidRefresh(TOKEN);
        verify(securityAuditService).audit(
                new AuditEntry(AuditAction.REFRESH, AuditOutcome.TOKEN_REUSED, userId, businessId, CLIENT_IP, true));
    }

    /**
     * Verifies signing out revokes the token's family in the token's tenant scope, then audits it with the owner in
     * the system scope.
     */
    @Test
    void signOutRevokesAndAudits() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.of(owner));
        when(refreshTokenService.revoke(TOKEN)).thenAnswer(inTenantScope(Optional.of(owner)));
        doAnswer(inSystemScope(null)).when(securityAuditService).audit(any());

        sessionService.signOut(TOKEN, CLIENT_IP);

        verify(securityAuditService).audit(
                new AuditEntry(AuditAction.SIGN_OUT, AuditOutcome.SUCCESS, userId, businessId, CLIENT_IP, true));
    }

    /**
     * Verifies signing out with a genuine token whose row isn't found (unknown, or in another business) succeeds
     * quietly, with nothing audited.
     */
    @Test
    void signOutWithUnknownTokenAuditsNothing() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.of(owner));
        when(refreshTokenService.revoke(TOKEN)).thenReturn(Optional.empty());

        sessionService.signOut(TOKEN, CLIENT_IP);

        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies signing out with a token that isn't a genuine refresh token succeeds without a lookup or an audit.
     */
    @Test
    void signOutIgnoresTokenWithoutOwner() {
        when(refreshTokenService.owner(TOKEN)).thenReturn(Optional.empty());

        sessionService.signOut(TOKEN, CLIENT_IP);

        verify(refreshTokenService, never()).revoke(anyString());
        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies signing out without a token does nothing past the rate limit.
     */
    @Test
    void signOutWithoutTokenDoesNothing() {
        sessionService.signOut(null, CLIENT_IP);

        verify(rateLimitService).requireIpAllowed(RateLimitScope.REFRESH, CLIENT_IP);
        verifyNoInteractions(refreshTokenService, securityAuditService);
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

    /**
     * Returns an answer that checks it runs in the system scope, then returns {@code result}.
     *
     * @param result the stub's result
     * @param <T>    the result type
     * @return the answer
     */
    private static <T> Answer<T> inSystemScope(T result) {
        return invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return result;
        };
    }

    /**
     * Returns an answer that checks it runs in the test tenant's scope, then returns {@code result}.
     *
     * @param result the stub's result
     * @param <T>    the result type
     * @return the answer
     */
    private <T> Answer<T> inTenantScope(T result) {
        return invocation -> {
            assertThat(TenantContext.currentIfPresent()).contains(tenantId);
            return result;
        };
    }
}
