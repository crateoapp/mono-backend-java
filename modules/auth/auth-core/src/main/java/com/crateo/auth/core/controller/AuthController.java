package com.crateo.auth.core.controller;

import static com.crateo.auth.core.constant.AuthWebConstants.CLIENT_WEB;
import static com.crateo.platform.security.SecurityConstants.HEADER_CRATEO_CLIENT;

import com.crateo.auth.core.component.RefreshCookies;
import com.crateo.auth.core.dto.request.RefreshReq;
import com.crateo.auth.core.dto.request.SelectBusinessReq;
import com.crateo.auth.core.dto.request.SignInReq;
import com.crateo.auth.core.dto.response.SelectionRes;
import com.crateo.auth.core.dto.response.SignInRes;
import com.crateo.auth.core.dto.response.TokenRes;
import com.crateo.auth.core.model.IssuedTokens;
import com.crateo.auth.core.model.SignInResult.SelectionRequired;
import com.crateo.auth.core.model.SignInResult.SignedIn;
import com.crateo.auth.core.model.SignInResult;
import com.crateo.auth.core.service.SessionService;
import com.crateo.auth.core.service.SignInService;
import com.crateo.platform.contracts.response.ApiResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-in, business selection, token refresh and sign-out, open without an access token. Every response that carries
 * a token is sent with {@code Cache-Control: no-store}. The web app ({@code X-Crateo-Client: web}) gets and sends its
 * refresh token in the {@code HttpOnly} cookie and never sees it; other clients use the body. The client IP is the
 * request's remote address, which Tomcat takes from {@code X-Forwarded-For} only when the request came through a
 * trusted proxy ({@code server.forward-headers-strategy: native}). Success bodies are wrapped in {@code ApiResult}.
 */
@RestController
@RequestMapping("/api/v1/auth/public")
public class AuthController {

    private final SignInService signInService;
    private final SessionService sessionService;
    private final RefreshCookies refreshCookies;

    /**
     * Creates the controller.
     *
     * @param signInService  signs users in
     * @param sessionService refreshes and ends sessions
     * @param refreshCookies the web app's refresh-token cookie
     */
    public AuthController(SignInService signInService, SessionService sessionService,
                          RefreshCookies refreshCookies) {
        this.signInService = signInService;
        this.sessionService = sessionService;
        this.refreshCookies = refreshCookies;
    }

    /**
     * Signs in with email and password: the tokens of the user's only business, or the businesses to choose from.
     *
     * @param body    the email and password
     * @param client  the {@code X-Crateo-Client} header, if any
     * @param request the request, for the client IP
     * @return {@code 200} with the sign-in result as {@code data}
     */
    @PostMapping("/sign-in")
    public ResponseEntity<ApiResult<SignInRes>> signIn(@Valid @RequestBody SignInReq body,
                                                       @RequestHeader(name = HEADER_CRATEO_CLIENT, required = false)
                                                       @Nullable String client,
                                                       HttpServletRequest request) {
        SignInResult result = signInService.signIn(body.email(), body.password(), request.getRemoteAddr());
        return switch (result) {
            case SignedIn(IssuedTokens tokens) -> withTokens(tokens, isWeb(client), SignInRes::signedIn);
            case SelectionRequired selection -> noStore()
                    .body(ApiResult.of(SignInRes.selectionRequired(SelectionRes.of(selection))));
        };
    }

    /**
     * Signs in to the business chosen after a sign-in that returned several.
     *
     * @param body    the selection token and the chosen business
     * @param client  the {@code X-Crateo-Client} header, if any
     * @param request the request, for the client IP
     * @return {@code 200} with the session's tokens as {@code data}
     */
    @PostMapping("/sign-in/business")
    public ResponseEntity<ApiResult<TokenRes>> selectBusiness(@Valid @RequestBody SelectBusinessReq body,
                                                              @RequestHeader(name = HEADER_CRATEO_CLIENT,
                                                                      required = false)
                                                              @Nullable String client,
                                                              HttpServletRequest request) {
        IssuedTokens tokens = signInService.selectBusiness(body.selectionToken(), body.businessId(),
                request.getRemoteAddr());
        return withTokens(tokens, isWeb(client), Function.identity());
    }

    /**
     * Exchanges the refresh token (cookie for the web app, body otherwise) for a new access token and the next
     * refresh token.
     *
     * @param body    the refresh token, for clients other than the web app
     * @param client  the {@code X-Crateo-Client} header, if any
     * @param request the request, for the cookie and the client IP
     * @return {@code 200} with the new tokens as {@code data}
     */
    @PostMapping("/token/refresh")
    public ResponseEntity<ApiResult<TokenRes>> refresh(@Valid @RequestBody(required = false) @Nullable RefreshReq body,
                                                       @RequestHeader(name = HEADER_CRATEO_CLIENT, required = false)
                                                       @Nullable String client,
                                                       HttpServletRequest request) {
        boolean web = isWeb(client);
        IssuedTokens tokens = sessionService.refresh(refreshToken(web, body, request), request.getRemoteAddr());
        return withTokens(tokens, web, Function.identity());
    }

    /**
     * Ends the session of the refresh token (cookie for the web app, body otherwise), and deletes the web app's
     * cookie. Succeeds even when the token is missing or already unknown.
     *
     * @param body    the refresh token, for clients other than the web app
     * @param client  the {@code X-Crateo-Client} header, if any
     * @param request the request, for the cookie and the client IP
     * @return {@code 204}
     */
    @PostMapping("/sign-out")
    public ResponseEntity<Void> signOut(@Valid @RequestBody(required = false) @Nullable RefreshReq body,
                                        @RequestHeader(name = HEADER_CRATEO_CLIENT, required = false)
                                        @Nullable String client,
                                        HttpServletRequest request) {
        boolean web = isWeb(client);
        sessionService.signOut(refreshToken(web, body, request), request.getRemoteAddr());
        ResponseEntity.HeadersBuilder<?> response = ResponseEntity.noContent();
        if (web) {
            response.header(HttpHeaders.SET_COOKIE, refreshCookies.clear());
        }
        return response.build();
    }

    /**
     * Tells whether the caller is the web app.
     *
     * @param client the {@code X-Crateo-Client} header, if any
     * @return {@code true} for {@code web}
     */
    private static boolean isWeb(@Nullable String client) {
        return CLIENT_WEB.equals(client);
    }

    /**
     * Returns the refresh token the caller sent: the cookie's for the web app, the body's otherwise.
     *
     * @param web     whether the caller is the web app
     * @param body    the body, if any
     * @param request the request
     * @return the token, or {@code null} when none was sent
     */
    private @Nullable String refreshToken(boolean web, @Nullable RefreshReq body, HttpServletRequest request) {
        if (web) {
            return refreshCookies.read(request).orElse(null);
        }
        return Objects.isNull(body) ? null : body.refreshToken();
    }

    /**
     * Builds a {@code 200} carrying {@code tokens} as the {@code ApiResult}'s {@code data}: for the web app the
     * refresh token goes in the cookie and is left out of the body.
     *
     * @param tokens the session's tokens
     * @param web    whether the caller is the web app
     * @param wrap   turns the token body into the endpoint's {@code data}
     * @param <T>    the {@code data} type
     * @return the response
     */
    private <T> ResponseEntity<ApiResult<T>> withTokens(IssuedTokens tokens, boolean web,
                                                        Function<TokenRes, T> wrap) {
        ResponseEntity.BodyBuilder response = noStore();
        if (web) {
            response.header(HttpHeaders.SET_COOKIE, refreshCookies.store(tokens.refresh()));
        }
        return response.body(ApiResult.of(wrap.apply(TokenRes.of(tokens, !web))));
    }

    /**
     * Starts a {@code 200} that no cache may keep (RFC 6749 §5.1).
     *
     * @return the response builder
     */
    private static ResponseEntity.BodyBuilder noStore() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore());
    }
}
