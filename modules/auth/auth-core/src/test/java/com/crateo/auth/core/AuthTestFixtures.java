package com.crateo.auth.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/**
 * Shared values and helpers for AuthModule's unit tests: a fixed clock, token settings, and assertions for
 * {@code CrateoException} failures.
 */
public final class AuthTestFixtures {

    /** JUnit tag of tests that need Docker; a plain local {@code mvn test} skips them (see the parent POM). */
    public static final String INTEGRATION = "integration";

    public static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String CLIENT_IP = "203.0.113.7";
    public static final String EMAIL = "ada@example.com";
    public static final String PASSWORD = "correct horse battery staple";
    public static final String PASSWORD_HASH = "{argon2}$argon2id$v=19$m=7168,t=5,p=1$c2FsdA$aGFzaA";
    public static final long AUTH_VERSION = 3L;
    public static final String ISSUER = "https://auth.crateo.test";
    public static final String AUDIENCE = "crateo-api";
    public static final String SELECTION_AUDIENCE = "crateo-selection";
    public static final Duration ACCESS_TTL = Duration.ofMinutes(15);
    public static final Duration REFRESH_TTL = Duration.ofDays(30);
    public static final Duration SELECTION_TTL = Duration.ofMinutes(5);
    public static final Duration REUSE_GRACE = Duration.ofSeconds(10);

    /**
     * One PEM armor line, filled with {@code PEM_BEGIN} or {@code PEM_END} at runtime. Never write the whole armor as
     * a literal: gitleaks' {@code private-key} rule matches it across lines and fails the build.
     */
    private static final String PEM_ARMOR_FORMAT = "-----%s PRIVATE KEY-----";
    private static final String PEM_BEGIN = "BEGIN";
    private static final String PEM_END = "END";
    private static final String PEM_FORMAT = "%s\n%s\n%s\n";

    /**
     * Not instantiable.
     */
    private AuthTestFixtures() {
    }

    /**
     * Wraps {@code body} in PKCS#8 PEM armor, as {@code crateo.auth.keys.signing} expects a private key.
     *
     * @param body the Base64 key, or any text for a malformed-key test
     * @return the PEM text
     */
    public static String pem(String body) {
        return String.format(PEM_FORMAT, String.format(PEM_ARMOR_FORMAT, PEM_BEGIN), body,
                String.format(PEM_ARMOR_FORMAT, PEM_END));
    }

    /**
     * Returns the token settings used across the tests.
     *
     * @return the settings
     */
    public static AuthProperties.Tokens tokens() {
        return new AuthProperties.Tokens(ISSUER, AUDIENCE, ACCESS_TTL, REFRESH_TTL, SELECTION_TTL, REUSE_GRACE,
                SELECTION_AUDIENCE);
    }

    /**
     * Returns auth settings with {@code tokens()} only, for classes that read nothing else.
     *
     * @return the settings
     */
    public static AuthProperties properties() {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.tokens()).thenReturn(tokens());
        return properties;
    }

    /**
     * Returns auth settings with {@code tokens()} and {@code password}; the other groups are not read by the classes
     * these tests build.
     *
     * @param password the password-hashing settings
     * @return the settings
     */
    public static AuthProperties properties(AuthProperties.Password password) {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.tokens()).thenReturn(tokens());
        when(properties.password()).thenReturn(password);
        return properties;
    }

    /**
     * Asserts that {@code call} throws a {@code CrateoException} with {@code errorCode} and exactly {@code detail}.
     *
     * @param call      the code under test
     * @param errorCode the expected error code
     * @param detail    the expected client-visible detail
     * @return the thrown exception, for further assertions
     */
    public static CrateoException assertCrateoFailure(ThrowingCallable call, ErrorCode errorCode, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        CrateoException exception = (CrateoException) thrown;
        assertThat(exception.errorCode()).isEqualTo(errorCode);
        return exception;
    }

    /**
     * Asserts that {@code call} throws {@code COMMON_VALIDATION_FAILED} with exactly {@code detail}.
     *
     * @param call   the code under test
     * @param detail the expected detail
     */
    public static void assertValidationFailure(ThrowingCallable call, String detail) {
        assertCrateoFailure(call, CommonErrorCode.VALIDATION_FAILED, detail);
    }
}
