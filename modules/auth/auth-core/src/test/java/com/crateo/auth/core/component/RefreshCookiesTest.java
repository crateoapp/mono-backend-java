package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.constant.AuthWebConstants.SAME_SITE_STRICT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.session.IssuedToken;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code RefreshCookies}: reading the refresh cookie from a request, and the {@code Set-Cookie} values
 * that store it (lifetime from the token, never negative) or clear it.
 */
class RefreshCookiesTest {

    private static final String COOKIE_NAME = "crateo_refresh";
    private static final String COOKIE_PATH = "/auth/api/v1/public";
    private static final String OTHER_COOKIE = "theme";
    private static final String TOKEN = "refresh-token-value";
    private static final Duration PAST = Duration.ofMinutes(1);

    private final RefreshCookies refreshCookies = refreshCookies(true);

    /**
     * Verifies {@code read} returns the refresh cookie's value, ignoring other cookies.
     */
    @Test
    void readReturnsRefreshCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(OTHER_COOKIE, OTHER_COOKIE), new Cookie(COOKIE_NAME, TOKEN));

        assertThat(refreshCookies.read(request)).contains(TOKEN);
    }

    /**
     * Verifies {@code read} is empty when the request has no refresh cookie.
     */
    @Test
    void readIsEmptyWithoutCookie() {
        assertThat(refreshCookies.read(new MockHttpServletRequest())).isEmpty();
    }

    /**
     * Verifies {@code store} writes an HTTP-only, secure, strict cookie on the configured path that lives as long as
     * the token.
     */
    @Test
    void storeWritesHardenedCookie() {
        String header = refreshCookies.store(new IssuedToken(TOKEN, NOW.plus(REFRESH_TTL)));

        assertThat(header).isEqualTo(expected(TOKEN, REFRESH_TTL, true));
    }

    /**
     * Verifies {@code store} never writes a negative lifetime for a token that has already expired.
     */
    @Test
    void storeClampsExpiredTokenToZero() {
        String header = refreshCookies.store(new IssuedToken(TOKEN, NOW.minus(PAST)));

        assertThat(header).isEqualTo(expected(TOKEN, Duration.ZERO, true));
    }

    /**
     * Verifies {@code clear} writes an empty cookie that expires at once, and {@code secure} follows the settings.
     */
    @Test
    void clearExpiresCookie() {
        assertThat(refreshCookies.clear()).isEqualTo(expected(StringUtils.EMPTY, Duration.ZERO, true));
        assertThat(refreshCookies(false).clear()).isEqualTo(expected(StringUtils.EMPTY, Duration.ZERO, false));
    }

    /**
     * Builds the cookie helper over the test settings.
     *
     * @param secure whether the cookie is HTTPS-only
     * @return the helper
     */
    private static RefreshCookies refreshCookies(boolean secure) {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.refreshCookie()).thenReturn(new AuthProperties.RefreshCookie(COOKIE_NAME, COOKIE_PATH, secure));
        return new RefreshCookies(properties, CLOCK);
    }

    /**
     * Returns the {@code Set-Cookie} value the helper should write.
     *
     * @param value  the cookie value
     * @param maxAge the cookie lifetime
     * @param secure whether the cookie is HTTPS-only
     * @return the header value
     */
    private static String expected(String value, Duration maxAge, boolean secure) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(SAME_SITE_STRICT)
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
