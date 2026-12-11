package com.crateo.notification.core.config;

import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_FROM_ADDRESS;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_FROM_NAME;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_CRON;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_ZONE;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests how {@code NotificationProperties} binds and validates: every default, a value that is set, the limits it
 * accepts, and the out-of-range values that stop the app at startup.
 */
class NotificationPropertiesTest {

    private static final Duration DEFAULT_LEASE = Duration.ofMinutes(2);
    private static final List<Duration> DEFAULT_RETRY_DELAYS =
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2));
    private static final int DEFAULT_MAX_ATTEMPTS = 5;
    private static final int DEFAULT_CORE_POOL_SIZE = 2;
    private static final int DEFAULT_MAX_POOL_SIZE = 4;
    private static final int DEFAULT_QUEUE_CAPACITY = 500;
    private static final Duration DEFAULT_AWAIT_TERMINATION = Duration.ofSeconds(30);
    private static final int DEFAULT_BATCH_SIZE = 50;
    private static final int DEFAULT_MAX_BATCHES = 10;
    private static final String CUSTOM_RETRY_DELAYS = "crateo.notification.email.retry-delays=10s,20s";
    private static final List<Duration> CUSTOM_RETRY_DELAYS_VALUE = List.of(Duration.ofSeconds(10),
            Duration.ofSeconds(20));
    private static final int CUSTOM_MAX_ATTEMPTS = 3;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(NotificationConfiguration.class);

    /**
     * Verifies every setting has its default when nothing is set.
     */
    @Test
    void bindsDefaults() {
        runner.run(context -> {
            NotificationProperties.Email email = context.getBean(NotificationProperties.class).email();

            assertThat(email.fromAddress()).isEqualTo(DEFAULT_EMAIL_FROM_ADDRESS);
            assertThat(email.fromName()).isEqualTo(DEFAULT_EMAIL_FROM_NAME);
            assertThat(email.lease()).isEqualTo(DEFAULT_LEASE);
            assertThat(email.retryDelays()).isEqualTo(DEFAULT_RETRY_DELAYS);
            assertThat(email.maxAttempts()).isEqualTo(DEFAULT_MAX_ATTEMPTS);
            assertThat(email.executor().corePoolSize()).isEqualTo(DEFAULT_CORE_POOL_SIZE);
            assertThat(email.executor().maxPoolSize()).isEqualTo(DEFAULT_MAX_POOL_SIZE);
            assertThat(email.executor().queueCapacity()).isEqualTo(DEFAULT_QUEUE_CAPACITY);
            assertThat(email.executor().awaitTermination()).isEqualTo(DEFAULT_AWAIT_TERMINATION);
            assertThat(email.retry().cron()).isEqualTo(DEFAULT_EMAIL_RETRY_CRON);
            assertThat(email.retry().zone()).isEqualTo(DEFAULT_EMAIL_RETRY_ZONE);
            assertThat(email.retry().batchSize()).isEqualTo(DEFAULT_BATCH_SIZE);
            assertThat(email.retry().maxBatchesPerRun()).isEqualTo(DEFAULT_MAX_BATCHES);
            assertThat(email.retry().lock()).isNotNull();
        });
    }

    /**
     * Verifies set retry delays replace the defaults, and the number of attempts follows them.
     */
    @Test
    void maxAttemptsFollowsRetryDelays() {
        runner.withPropertyValues(CUSTOM_RETRY_DELAYS).run(context -> {
            NotificationProperties.Email email = context.getBean(NotificationProperties.class).email();

            assertThat(email.retryDelays()).isEqualTo(CUSTOM_RETRY_DELAYS_VALUE);
            assertThat(email.maxAttempts()).isEqualTo(CUSTOM_MAX_ATTEMPTS);
        });
    }

    /**
     * Verifies the values at each limit are accepted.
     *
     * @param setting the setting at its limit
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "crateo.notification.email.lease=30s",
            "crateo.notification.email.retry-delays=1s",
            "crateo.notification.email.executor.core-pool-size=1",
            "crateo.notification.email.executor.max-pool-size=1",
            "crateo.notification.email.executor.queue-capacity=1",
            "crateo.notification.email.retry.batch-size=1",
            "crateo.notification.email.retry.batch-size=500",
            "crateo.notification.email.retry.max-batches-per-run=1"
    })
    void acceptsLimits(String setting) {
        runner.withPropertyValues(setting).run(context -> assertThat(context).hasNotFailed());
    }

    /**
     * Verifies values out of range, and a sender address that is not one, stop the context from starting.
     *
     * @param setting the invalid setting
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "crateo.notification.email.from-address=not-an-address",
            "crateo.notification.email.from-name= ",
            "crateo.notification.email.lease=29s",
            "crateo.notification.email.retry-delays=0s",
            "crateo.notification.email.executor.core-pool-size=0",
            "crateo.notification.email.executor.max-pool-size=0",
            "crateo.notification.email.executor.queue-capacity=0",
            "crateo.notification.email.retry.cron=not a cron",
            "crateo.notification.email.retry.batch-size=0",
            "crateo.notification.email.retry.batch-size=501",
            "crateo.notification.email.retry.max-batches-per-run=0"
    })
    void rejectsOutOfRange(String setting) {
        runner.withPropertyValues(setting).run(context -> assertThat(context).hasFailed());
    }
}
