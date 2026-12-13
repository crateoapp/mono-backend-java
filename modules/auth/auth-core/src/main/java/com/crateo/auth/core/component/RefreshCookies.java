package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.AuthWebConstants.SAME_SITE_STRICT;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.session.IssuedToken;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.util.WebUtils;

/**
 * Reads and writes the web app's refresh-token cookie: {@code HttpOnly} so page scripts never see it,
 * {@code Secure}, {@code SameSite=Strict}, and sent only to {@code /auth/api/v1/public}.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 */
@Component
@Validated
public class RefreshCookies {

    private final AuthProperties.RefreshCookie settings;
    private final Clock clock;

    /**
     * Creates the cookie helper.
     *
     * @param properties the auth settings, for the cookie's name, path and {@code Secure} flag
     * @param clock      the clock for the cookie's lifetime
     */
    public RefreshCookies(AuthProperties properties, Clock clock) {
        this.settings = properties.refreshCookie();
        this.clock = clock;
    }

    /**
     * Returns the refresh token in {@code request}'s cookie, if any.
     *
     * @param request the request
     * @return the token, or empty when there is no cookie
     * @throws ConstraintViolationException when {@code request} is null
     */
    public Optional<String> read(@NotNull HttpServletRequest request) {
        return Optional.ofNullable(WebUtils.getCookie(request, settings.name())).map(Cookie::getValue);
    }

    /**
     * Returns the {@code Set-Cookie} value that stores {@code refresh} until it expires.
     *
     * @param refresh the refresh token
     * @return the header value
     * @throws ConstraintViolationException when {@code refresh} is null or invalid
     */
    public String store(@NotNull @Valid IssuedToken refresh) {
        Duration lifetime = Duration.between(clock.instant(), refresh.expiresAt());
        return cookie(refresh.value(), lifetime.isNegative() ? Duration.ZERO : lifetime);
    }

    /**
     * Returns the {@code Set-Cookie} value that deletes the cookie, for sign-out.
     *
     * @return the header value
     */
    public String clear() {
        return cookie(StringUtils.EMPTY, Duration.ZERO);
    }

    /**
     * Builds the cookie with {@code value} and {@code maxAge}.
     *
     * @param value  the cookie value
     * @param maxAge how long the browser keeps it; zero deletes it
     * @return the {@code Set-Cookie} header value
     */
    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(settings.name(), value)
                .httpOnly(true)
                .secure(settings.secure())
                .sameSite(SAME_SITE_STRICT)
                .path(settings.path())
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
