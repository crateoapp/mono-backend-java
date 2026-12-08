package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.AuthWebConstants.FIELD_CLOCK;
import static com.crateo.auth.core.constant.AuthWebConstants.FIELD_PROPERTIES;
import static com.crateo.auth.core.constant.AuthWebConstants.FIELD_REFRESH;
import static com.crateo.auth.core.constant.AuthWebConstants.FIELD_REQUEST;
import static com.crateo.auth.core.constant.AuthWebConstants.SAME_SITE_STRICT;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.platform.contracts.Guards;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * Reads and writes the web app's refresh-token cookie: {@code HttpOnly} so page scripts never see it,
 * {@code Secure}, {@code SameSite=Strict}, and sent only to {@code /api/v1/auth/public}.
 */
@Component
public class RefreshCookies {

    private final AuthProperties.RefreshCookie settings;
    private final Clock clock;

    /**
     * Creates the cookie helper.
     *
     * @param properties the auth settings, for the cookie's name, path and {@code Secure} flag
     * @param clock      the clock for the cookie's lifetime
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public RefreshCookies(@NotNull AuthProperties properties, @NotNull Clock clock) {
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        this.settings = properties.refreshCookie();
        this.clock = clock;
    }

    /**
     * Returns the refresh token in {@code request}'s cookie, if any.
     *
     * @param request the request
     * @return the token, or empty when there is no cookie
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code request} is null
     */
    public Optional<String> read(@NotNull HttpServletRequest request) {
        Guards.requireNonNull(request, FIELD_REQUEST);
        return Optional.ofNullable(WebUtils.getCookie(request, settings.name())).map(Cookie::getValue);
    }

    /**
     * Returns the {@code Set-Cookie} value that stores {@code refresh} until it expires.
     *
     * @param refresh the refresh token
     * @return the header value
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code refresh} is null
     */
    public String store(@NotNull @Valid IssuedToken refresh) {
        Guards.requireNonNull(refresh, FIELD_REFRESH);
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
