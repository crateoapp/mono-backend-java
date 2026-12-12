package com.crateo.verification.core.config;

import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.verification.core.VerificationTestFixtures.INVITE_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.INVITE_URL;
import static com.crateo.verification.core.VerificationTestFixtures.LINK_URL;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_URL;
import static com.crateo.verification.core.VerificationTestFixtures.RETENTION;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_VERIFICATION_CLEANUP_CRON;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_SECURE_RANDOM;
import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests how {@code VerificationConfiguration} wires {@code VerificationProperties} and the token random source: every
 * default, the links' pages that have none and must be set, the limits it accepts, and the values that stop the app at
 * startup.
 */
class VerificationPropertiesTest {

    private static final String URL_PROPERTY_FORMAT = "crateo.verification.email-verification.url=%s";
    private static final String URL_PROPERTY = String.format(URL_PROPERTY_FORMAT, LINK_URL);
    private static final String RESET_URL_PROPERTY_FORMAT = "crateo.verification.password-reset.url=%s";
    private static final String RESET_URL_PROPERTY = String.format(RESET_URL_PROPERTY_FORMAT, RESET_URL);
    private static final String INVITE_URL_PROPERTY_FORMAT = "crateo.verification.invite.url=%s";
    private static final String INVITE_URL_PROPERTY = String.format(INVITE_URL_PROPERTY_FORMAT, INVITE_URL);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(VerificationConfiguration.class);

    /**
     * Verifies every setting but the links' pages has its default, the reset link lasting {@code RESET_TTL} and the
     * invite link {@code INVITE_TTL}, and the token random source is registered.
     */
    @Test
    void bindsDefaults() {
        runner.withPropertyValues(URL_PROPERTY, RESET_URL_PROPERTY, INVITE_URL_PROPERTY).run(context -> {
            VerificationProperties properties = context.getBean(VerificationProperties.class);

            assertThat(properties.emailVerification().url()).isEqualTo(LINK_URL);
            assertThat(properties.emailVerification().ttl()).isEqualTo(TTL);
            assertThat(properties.passwordReset().url()).isEqualTo(RESET_URL);
            assertThat(properties.passwordReset().ttl()).isEqualTo(RESET_TTL);
            assertThat(properties.invite().url()).isEqualTo(INVITE_URL);
            assertThat(properties.invite().ttl()).isEqualTo(INVITE_TTL);
            assertThat(properties.cleanup().cron()).isEqualTo(DEFAULT_VERIFICATION_CLEANUP_CRON);
            assertThat(properties.cleanup().zone()).isEqualTo(DEFAULT_RETENTION_ZONE);
            assertThat(properties.cleanup().retention()).isEqualTo(RETENTION);
            assertThat(properties.cleanup().batchSize()).isEqualTo(Integer.parseInt(DEFAULT_RETENTION_BATCH_SIZE));
            assertThat(properties.cleanup().maxBatchesPerRun())
                    .isEqualTo(Integer.parseInt(DEFAULT_RETENTION_MAX_BATCHES));
            assertThat(properties.cleanup().lock()).isNotNull();
            assertThat(context.getBean(VERIFICATION_SECURE_RANDOM, SecureRandom.class)).isNotNull();
        });
    }

    /**
     * Verifies the app does not start when any link's page is not set, since none has a default.
     *
     * @param missing the one page that is left out
     */
    @ParameterizedTest
    @MethodSource("urlProperties")
    void requiresEveryUrl(String missing) {
        String[] others = urlProperties().filter(setting -> !setting.equals(missing)).toArray(String[]::new);

        runner.withPropertyValues(others).run(context -> assertThat(context).hasFailed());
    }

    /**
     * Verifies the values at each limit, and the URL shapes allowed, are accepted.
     *
     * @param setting the setting at its limit
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "crateo.verification.email-verification.url=http://localhost:5173/verify-email",
            "crateo.verification.email-verification.url=https://app.crateo.test/verify?source=email",
            "crateo.verification.email-verification.ttl=5m",
            "crateo.verification.password-reset.ttl=5m",
            "crateo.verification.invite.ttl=5m",
            "crateo.verification.cleanup.retention=1d",
            "crateo.verification.cleanup.batch-size=1",
            "crateo.verification.cleanup.batch-size=10000",
            "crateo.verification.cleanup.max-batches-per-run=1"
    })
    void acceptsLimits(String setting) {
        runner.withPropertyValues(URL_PROPERTY, RESET_URL_PROPERTY, INVITE_URL_PROPERTY, setting)
                .run(context -> assertThat(context).hasNotFailed());
    }

    /**
     * Verifies values out of range, and a link page that is not an absolute http(s) URL without a fragment, stop the
     * context from starting.
     *
     * @param setting the invalid setting
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "crateo.verification.email-verification.url= ",
            "crateo.verification.email-verification.url=app.crateo.test/verify-email",
            "crateo.verification.email-verification.url=ftp://app.crateo.test/verify-email",
            "crateo.verification.email-verification.url=https://app.crateo.test/verify-email#section",
            "crateo.verification.email-verification.url=https://app.crateo.test/verify email",
            "crateo.verification.email-verification.ttl=4m",
            "crateo.verification.password-reset.url=ftp://app.crateo.test/reset-password",
            "crateo.verification.password-reset.url=https://app.crateo.test/reset-password#section",
            "crateo.verification.password-reset.ttl=4m",
            "crateo.verification.invite.url=ftp://app.crateo.test/accept-invite",
            "crateo.verification.invite.url=https://app.crateo.test/accept-invite#section",
            "crateo.verification.invite.ttl=4m",
            "crateo.verification.cleanup.cron=not a cron",
            "crateo.verification.cleanup.zone= ",
            "crateo.verification.cleanup.retention=23h",
            "crateo.verification.cleanup.batch-size=0",
            "crateo.verification.cleanup.batch-size=10001",
            "crateo.verification.cleanup.max-batches-per-run=0"
    })
    void rejectsOutOfRange(String setting) {
        runner.withPropertyValues(URL_PROPERTY, RESET_URL_PROPERTY, INVITE_URL_PROPERTY, setting)
                .run(context -> assertThat(context).hasFailed());
    }

    /**
     * Returns the setting of every link's page, each set to its test value.
     *
     * @return the settings
     */
    static Stream<String> urlProperties() {
        return Stream.of(URL_PROPERTY, RESET_URL_PROPERTY, INVITE_URL_PROPERTY);
    }
}
