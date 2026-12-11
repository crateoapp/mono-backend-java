package com.crateo.verification.core.config;

import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.verification.core.VerificationTestFixtures.LINK_URL;
import static com.crateo.verification.core.VerificationTestFixtures.RETENTION;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_VERIFICATION_CLEANUP_CRON;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_SECURE_RANDOM;
import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests how {@code VerificationConfiguration} wires {@code VerificationProperties} and the token random source: every
 * default, the link's page that has none and must be set, the limits it accepts, and the values that stop the app at
 * startup.
 */
class VerificationPropertiesTest {

    private static final String URL_PROPERTY_FORMAT = "crateo.verification.email-verification.url=%s";
    private static final String URL_PROPERTY = String.format(URL_PROPERTY_FORMAT, LINK_URL);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(VerificationConfiguration.class);

    /**
     * Verifies every setting but the link's page has its default, and the token random source is registered.
     */
    @Test
    void bindsDefaults() {
        runner.withPropertyValues(URL_PROPERTY).run(context -> {
            VerificationProperties properties = context.getBean(VerificationProperties.class);

            assertThat(properties.emailVerification().url()).isEqualTo(LINK_URL);
            assertThat(properties.emailVerification().ttl()).isEqualTo(TTL);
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
     * Verifies the app does not start when the link's page is not set, since it has no default.
     */
    @Test
    void requiresUrl() {
        runner.run(context -> assertThat(context).hasFailed());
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
            "crateo.verification.cleanup.retention=1d",
            "crateo.verification.cleanup.batch-size=1",
            "crateo.verification.cleanup.batch-size=10000",
            "crateo.verification.cleanup.max-batches-per-run=1"
    })
    void acceptsLimits(String setting) {
        runner.withPropertyValues(URL_PROPERTY, setting).run(context -> assertThat(context).hasNotFailed());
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
            "crateo.verification.cleanup.cron=not a cron",
            "crateo.verification.cleanup.zone= ",
            "crateo.verification.cleanup.retention=23h",
            "crateo.verification.cleanup.batch-size=0",
            "crateo.verification.cleanup.batch-size=10001",
            "crateo.verification.cleanup.max-batches-per-run=0"
    })
    void rejectsOutOfRange(String setting) {
        runner.withPropertyValues(URL_PROPERTY, setting).run(context -> assertThat(context).hasFailed());
    }
}
