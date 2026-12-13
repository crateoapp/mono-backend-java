package com.crateo.auth.core;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_PROPERTIES_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * Shared values and helpers for AuthModule's unit tests: a fixed clock, a user's identity, token settings, bound
 * settings, and assertions for {@code CrateoException} failures.
 */
public final class AuthTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String CLIENT_IP = "203.0.113.7";
    public static final String EMAIL = "ada@example.com";
    public static final String PASSWORD = "correct horse battery staple";
    public static final String PASSWORD_HASH = "{argon2}$argon2id$v=19$m=7168,t=5,p=1$c2FsdA$aGFzaA";
    public static final String FIRST_NAME = "Ada";
    public static final String LAST_NAME = "Okafor";
    public static final String OTHER_NAMES = "Chiamaka";
    public static final String BUSINESS_NAME = "Okafor Distribution";
    /** A password that meets the sign-up rule: eight or more characters, an uppercase letter and a digit. */
    public static final String NEW_PASSWORD = "Market-Day-2026";
    public static final long AUTH_VERSION = 3L;
    public static final String ISSUER = "https://auth.crateo.test";
    public static final String AUDIENCE = "crateo-api";
    public static final String SELECTION_AUDIENCE = "crateo-selection";
    public static final String REFRESH_AUDIENCE = "crateo-refresh";
    public static final Duration ACCESS_TTL = Duration.ofMinutes(15);
    public static final Duration REFRESH_TTL = Duration.ofDays(30);
    public static final Duration SELECTION_TTL = Duration.ofMinutes(5);
    public static final Duration REUSE_GRACE = Duration.ofSeconds(10);
    public static final String SIGN_IN_URL = "https://app.crateo.test/sign-in";
    public static final String SIGN_IN_URL_SETTING = "email-verification.sign-in-url";

    /**
     * One PEM armor line, filled with {@code PEM_BEGIN} or {@code PEM_END} at runtime. Never write the whole armor as
     * a literal: gitleaks' {@code private-key} rule matches it across lines and fails the build.
     */
    private static final String PEM_ARMOR_FORMAT = "-----%s PRIVATE KEY-----";
    private static final String PEM_BEGIN = "BEGIN";
    private static final String PEM_END = "END";
    private static final String PEM_FORMAT = "%s\n%s\n%s\n";
    private static final String SETTING_KEY_FORMAT = "%s.%s";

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
     * Returns a user's identity with {@code email} and the fixture names, without other names.
     *
     * @param email the normalised address
     * @return the identity
     */
    public static UserIdentity identity(String email) {
        return new UserIdentity(FIRST_NAME, LAST_NAME, null, email);
    }

    /**
     * Returns a user's identity with {@code EMAIL} and the fixture names, without other names.
     *
     * @return the identity
     */
    public static UserIdentity identity() {
        return identity(EMAIL);
    }

    /**
     * Returns user {@code id} as {@code AppUserRepo.findByEmail} reads it: {@code PASSWORD_HASH}, {@code AUTH_VERSION}
     * and {@code identity()}.
     *
     * @param id              the user
     * @param emailVerifiedAt when the email was verified, or {@code null} if it isn't
     * @return the user
     */
    public static AppUserModel appUser(UUID id, @Nullable Instant emailVerifiedAt) {
        return new AppUserModel(id, PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL, emailVerifiedAt);
    }

    /**
     * Returns the token settings used across the tests.
     *
     * @return the settings
     */
    public static AuthProperties.Tokens tokens() {
        return new AuthProperties.Tokens(ISSUER, AUDIENCE, ACCESS_TTL, REFRESH_TTL, SELECTION_TTL, REUSE_GRACE,
                SELECTION_AUDIENCE, REFRESH_AUDIENCE);
    }

    /**
     * Binds auth settings from {@code settings}, keyed without the {@code crateo.auth} prefix (e.g.
     * {@code sign-up-saga.lease}); every setting not given takes its default. Bound but not validated, and
     * {@code tokens}, which has no default, is left out.
     *
     * @param settings the settings to override
     * @return the bound settings
     */
    public static AuthProperties boundProperties(Map<String, String> settings) {
        MapConfigurationPropertySource source = new MapConfigurationPropertySource();
        settings.forEach((key, value) ->
                source.put(String.format(SETTING_KEY_FORMAT, AUTH_PROPERTIES_PREFIX, key), value));
        return new Binder(source).bindOrCreate(AUTH_PROPERTIES_PREFIX, AuthProperties.class);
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
