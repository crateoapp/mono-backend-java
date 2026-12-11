package com.crateo.notification.core;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_PROPERTIES_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.notification.core.config.NotificationProperties;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * Shared values and helpers for NotificationModule's tests: a fixed clock, a recipient and the parameters of an
 * {@code EMAIL_VERIFICATION} email, the module's settings bound the way Spring binds them, and an assertion for
 * {@code CrateoException} validation failures.
 */
public final class NotificationTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final EmailTemplate TEMPLATE = EmailTemplate.EMAIL_VERIFICATION;
    public static final String RECIPIENT = "ada@example.com";
    public static final String FIRST_NAME = "Ada";
    public static final String VERIFICATION_URL = "https://app.crateo.test/verify?token=secret";
    public static final Map<String, String> PARAMS =
            Map.of(PARAM_FIRST_NAME, FIRST_NAME, PARAM_VERIFICATION_URL, VERIFICATION_URL);
    private static final String SETTING_KEY_FORMAT = "%s.%s";
    /** The settings with every default, as an app with nothing under {@code crateo.notification} gets them. */
    public static final NotificationProperties PROPERTIES = properties(Map.of());

    /**
     * Not instantiable.
     */
    private NotificationTestFixtures() {
    }

    /**
     * Binds the notification settings from {@code settings}, keyed relative to {@code crateo.notification} (e.g.
     * {@code email.retry.batch-size}), with Spring's defaults for every key not given.
     *
     * @param settings the values to set
     * @return the bound settings
     */
    public static NotificationProperties properties(Map<String, String> settings) {
        MapConfigurationPropertySource source = new MapConfigurationPropertySource();
        settings.forEach((key, value) ->
                source.put(String.format(SETTING_KEY_FORMAT, NOTIFICATION_PROPERTIES_PREFIX, key), value));
        return new Binder(source).bindOrCreate(NOTIFICATION_PROPERTIES_PREFIX, NotificationProperties.class);
    }

    /**
     * Builds a valid {@code EMAIL_VERIFICATION} command with a fresh key.
     *
     * @return the command
     */
    public static SendEmailCommand sendEmailCommand() {
        return new SendEmailCommand(IdempotencyKey.of(Ids.newId()), TEMPLATE, RECIPIENT, PARAMS);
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
