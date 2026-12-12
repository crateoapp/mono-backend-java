package com.crateo.verification.core;

import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_PROPERTIES_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.util.Sha256;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.core.config.VerificationProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * Shared values and helpers for VerificationModule's tests: a fixed clock, a user and their email, a token and its
 * hash, the module's settings bound the way Spring binds them, and an assertion for {@code CrateoException}
 * validation failures.
 */
public final class VerificationTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String EMAIL = "ada@example.com";
    public static final String FIRST_NAME = "Ada";
    /**
     * A token for tests. Obviously fake and low-entropy, so secret scanners don't take it for a real one; its shape
     * doesn't matter, since only its hash is ever compared.
     */
    public static final String TOKEN = "test-verification-token";
    public static final byte[] TOKEN_HASH = Sha256.digest(TOKEN);
    public static final String LINK_URL = "https://app.crateo.test/verify-email";
    /** The default {@code crateo.verification.email-verification.ttl}. */
    public static final Duration TTL = Duration.ofHours(24);
    /** The default {@code crateo.verification.cleanup.retention}. */
    public static final Duration RETENTION = Duration.ofDays(7);
    public static final String URL_SETTING = "email-verification.url";
    public static final String RESET_URL = "https://app.crateo.test/reset-password";
    public static final String RESET_URL_SETTING = "password-reset.url";
    /** The default {@code crateo.verification.password-reset.ttl}. */
    public static final Duration RESET_TTL = Duration.ofMinutes(15);
    public static final String INVITE_URL = "https://app.crateo.test/accept-invite";
    public static final String INVITE_URL_SETTING = "invite.url";
    /** The default {@code crateo.verification.invite.ttl}. */
    public static final Duration INVITE_TTL = Duration.ofDays(7);
    public static final String INVITER_NAME = "Grace";
    public static final String BUSINESS_NAME = "Ada Stores";
    private static final String SETTING_KEY_FORMAT = "%s.%s";
    /** The settings with every default, and the links' pages, which have none. */
    public static final VerificationProperties PROPERTIES = properties(Map.of());

    /**
     * Not instantiable.
     */
    private VerificationTestFixtures() {
    }

    /**
     * Binds the verification settings from {@code settings}, keyed relative to {@code crateo.verification} (e.g.
     * {@code cleanup.batch-size}), with {@code LINK_URL}, {@code RESET_URL} and {@code INVITE_URL} as the links' pages
     * unless given, and Spring's defaults for every other key not given.
     *
     * @param settings the values to set
     * @return the bound settings
     */
    public static VerificationProperties properties(Map<String, String> settings) {
        Map<String, String> all = new HashMap<>(Map.of(URL_SETTING, LINK_URL, RESET_URL_SETTING, RESET_URL,
                INVITE_URL_SETTING, INVITE_URL));
        all.putAll(settings);
        MapConfigurationPropertySource source = new MapConfigurationPropertySource();
        all.forEach((key, value) ->
                source.put(String.format(SETTING_KEY_FORMAT, VERIFICATION_PROPERTIES_PREFIX, key), value));
        return new Binder(source).bindOrCreate(VERIFICATION_PROPERTIES_PREFIX, VerificationProperties.class);
    }

    /**
     * Builds a valid command for {@code userId} with a fresh key.
     *
     * @param userId the user to verify
     * @return the command
     */
    public static StartEmailVerificationCommand startCommand(UUID userId) {
        return new StartEmailVerificationCommand(IdempotencyKey.of(Ids.newId()), userId, EMAIL, FIRST_NAME);
    }

    /**
     * Builds a valid password-reset command for {@code userId} with a fresh key.
     *
     * @param userId the user who asked
     * @return the command
     */
    public static StartPasswordResetCommand resetCommand(UUID userId) {
        return new StartPasswordResetCommand(IdempotencyKey.of(Ids.newId()), userId, EMAIL, FIRST_NAME);
    }

    /**
     * Builds a valid invite command for {@code inviteId} with a fresh key.
     *
     * @param inviteId the invite the link accepts
     * @return the command
     */
    public static StartInviteCommand inviteCommand(UUID inviteId) {
        return new StartInviteCommand(IdempotencyKey.of(Ids.newId()), inviteId, EMAIL, INVITER_NAME, BUSINESS_NAME);
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    public static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
