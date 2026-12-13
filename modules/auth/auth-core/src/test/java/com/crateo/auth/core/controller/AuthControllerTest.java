package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.SELECTION_TTL;
import static com.crateo.auth.core.constant.AuthWebConstants.CLIENT_WEB;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.RefreshCookies;
import com.crateo.auth.core.dto.request.session.RefreshReq;
import com.crateo.auth.core.dto.request.session.SelectBusinessReq;
import com.crateo.auth.core.dto.request.session.SignInReq;
import com.crateo.auth.core.dto.response.session.SelectionRes;
import com.crateo.auth.core.dto.response.session.SignInRes;
import com.crateo.auth.core.dto.response.session.TokenRes;
import com.crateo.auth.core.dto.response.signup.VerificationRes;
import com.crateo.auth.core.enums.SignInStatus;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.IssuedTokens;
import com.crateo.auth.core.model.session.SignInResult.EmailVerificationRequired;
import com.crateo.auth.core.model.session.SignInResult.SelectionRequired;
import com.crateo.auth.core.model.session.SignInResult.SignedIn;
import com.crateo.auth.core.service.session.SessionService;
import com.crateo.auth.core.service.session.SignInService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code AuthController} called directly, with its services mocked: each route's {@code ApiResult}
 * body, the refresh token in the body for apps and in the cookie for the web app, and the business ID passed on as a
 * {@code TenantId}.
 */
class AuthControllerTest {

    private static final String SELECTION_TOKEN = "selection-token";
    private static final String ACCESS_TOKEN = "access-token";
    private static final String REFRESH_TOKEN = "refresh-token";
    private static final String COOKIE = "crateo_refresh=refresh-token";
    private static final String CLEARED_COOKIE = "crateo_refresh=";
    private static final String NO_CLIENT = null;

    private final SignInService signInService = mock(SignInService.class);
    private final SessionService sessionService = mock(SessionService.class);
    private final RefreshCookies refreshCookies = mock(RefreshCookies.class);
    private final AuthController authController = new AuthController(signInService, sessionService, refreshCookies);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    private final UUID businessId = Ids.newId();
    private final TenantId tenantId = TenantId.of(businessId);
    private final IssuedToken refresh = new IssuedToken(REFRESH_TOKEN, NOW.plus(REFRESH_TTL));
    private final IssuedTokens tokens =
            new IssuedTokens(tenantId, new IssuedToken(ACCESS_TOKEN, NOW.plus(ACCESS_TTL)), refresh);

    /**
     * Sets the caller's address the controller reads as the client IP.
     */
    @BeforeEach
    void setClientIp() {
        request.setRemoteAddr(CLIENT_IP);
    }

    /**
     * Verifies a sign-in into one business returns the tokens, refresh token included, and is never cached.
     */
    @Test
    void signInReturnsTokensForApps() {
        when(signInService.signIn(EMAIL, PASSWORD, CLIENT_IP)).thenReturn(new SignedIn(tokens));

        ResponseEntity<ApiResult<SignInRes>> response =
                authController.signIn(request, new SignInReq(EMAIL, PASSWORD), NO_CLIENT);

        assertOkNoStore(response);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(SignInRes.signedIn(TokenRes.of(tokens, true))));
        assertThat(response.getHeaders().containsHeader(HttpHeaders.SET_COOKIE)).isFalse();
    }

    /**
     * Verifies a sign-in by the web app sets the refresh cookie and leaves the token out of the body.
     */
    @Test
    void signInSetsCookieForWeb() {
        when(signInService.signIn(EMAIL, PASSWORD, CLIENT_IP)).thenReturn(new SignedIn(tokens));
        when(refreshCookies.store(refresh)).thenReturn(COOKIE);

        ResponseEntity<ApiResult<SignInRes>> response =
                authController.signIn(request, new SignInReq(EMAIL, PASSWORD), CLIENT_WEB);

        assertThat(response.getBody()).isEqualTo(ApiResult.of(SignInRes.signedIn(TokenRes.of(tokens, false))));
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).isEqualTo(COOKIE);
    }

    /**
     * Verifies a sign-in with several businesses returns the selection, never cached.
     */
    @Test
    void signInReturnsSelection() {
        SelectionRequired selection = new SelectionRequired(new IssuedToken(SELECTION_TOKEN, NOW.plus(SELECTION_TTL)),
                List.of(businessId));
        when(signInService.signIn(EMAIL, PASSWORD, CLIENT_IP)).thenReturn(selection);

        ResponseEntity<ApiResult<SignInRes>> response =
                authController.signIn(request, new SignInReq(EMAIL, PASSWORD), NO_CLIENT);

        assertOkNoStore(response);
        assertThat(response.getBody())
                .isEqualTo(ApiResult.of(SignInRes.selectionRequired(SelectionRes.of(selection))));
    }

    /**
     * Verifies a sign-in with an unverified email returns whether a link went out and when the next may be asked
     * for, never cached and with no cookie.
     */
    @Test
    void signInReturnsVerificationRequired() {
        EmailVerificationRequired pending = new EmailVerificationRequired(true, NOW);
        when(signInService.signIn(EMAIL, PASSWORD, CLIENT_IP)).thenReturn(pending);

        ResponseEntity<ApiResult<SignInRes>> response =
                authController.signIn(request, new SignInReq(EMAIL, PASSWORD), CLIENT_WEB);

        assertOkNoStore(response);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(new SignInRes(SignInStatus.EMAIL_VERIFICATION_REQUIRED,
                null, null, new VerificationRes(true, NOW))));
        assertThat(response.getHeaders().containsHeader(HttpHeaders.SET_COOKIE)).isFalse();
    }

    /**
     * Verifies the chosen business is passed on as a {@code TenantId} and the tokens are returned.
     */
    @Test
    void selectBusinessPassesTenantId() {
        when(signInService.selectBusiness(SELECTION_TOKEN, tenantId, CLIENT_IP)).thenReturn(tokens);

        ResponseEntity<ApiResult<TokenRes>> response =
                authController.selectBusiness(request, new SelectBusinessReq(SELECTION_TOKEN, businessId), NO_CLIENT);

        assertOkNoStore(response);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(TokenRes.of(tokens, true)));
    }

    /**
     * Verifies an app's refresh reads the token from the body.
     */
    @Test
    void refreshReadsBodyForApps() {
        when(sessionService.refresh(REFRESH_TOKEN, CLIENT_IP)).thenReturn(tokens);

        ResponseEntity<ApiResult<TokenRes>> response =
                authController.refresh(request, new RefreshReq(REFRESH_TOKEN), NO_CLIENT);

        assertThat(response.getBody()).isEqualTo(ApiResult.of(TokenRes.of(tokens, true)));
    }

    /**
     * Verifies an app's refresh without a body passes no token on.
     */
    @Test
    void refreshWithoutBodyPassesNoToken() {
        when(sessionService.refresh(null, CLIENT_IP)).thenReturn(tokens);

        authController.refresh(request, null, NO_CLIENT);

        verify(sessionService).refresh(null, CLIENT_IP);
    }

    /**
     * Verifies the web app's refresh reads the cookie and sets the next one.
     */
    @Test
    void refreshReadsCookieForWeb() {
        when(refreshCookies.read(request)).thenReturn(Optional.of(REFRESH_TOKEN));
        when(sessionService.refresh(REFRESH_TOKEN, CLIENT_IP)).thenReturn(tokens);
        when(refreshCookies.store(refresh)).thenReturn(COOKIE);

        ResponseEntity<ApiResult<TokenRes>> response = authController.refresh(request, null, CLIENT_WEB);

        assertThat(response.getBody()).isEqualTo(ApiResult.of(TokenRes.of(tokens, false)));
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).isEqualTo(COOKIE);
    }

    /**
     * Verifies the web app's sign-out without a cookie passes no token on and still clears the cookie.
     */
    @Test
    void signOutClearsCookieForWeb() {
        when(refreshCookies.read(request)).thenReturn(Optional.empty());
        when(refreshCookies.clear()).thenReturn(CLEARED_COOKIE);

        ResponseEntity<Void> response = authController.signOut(request, null, CLIENT_WEB);

        verify(sessionService).signOut(null, CLIENT_IP);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).isEqualTo(CLEARED_COOKIE);
    }

    /**
     * Verifies an app's sign-out reads the body and sets no cookie.
     */
    @Test
    void signOutReadsBodyForApps() {
        ResponseEntity<Void> response = authController.signOut(request, new RefreshReq(REFRESH_TOKEN), NO_CLIENT);

        verify(sessionService).signOut(REFRESH_TOKEN, CLIENT_IP);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getHeaders().containsHeader(HttpHeaders.SET_COOKIE)).isFalse();
    }

    /**
     * Asserts {@code response} is a {@code 200} marked {@code no-store}.
     *
     * @param response the response
     */
    private static void assertOkNoStore(ResponseEntity<?> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getCacheControl()).isEqualTo(CacheControl.noStore().getHeaderValue());
    }
}
