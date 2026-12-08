package com.crateo.platform.core.retention;

import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_CRON;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.platform.core.retention.RetentionTestFixtures.BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionTestFixtures.IDEMPOTENCY_RECORD_RETENTION;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_ATTEMPTS;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_DELAY;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_TTL;
import static com.crateo.platform.core.retention.RetentionTestFixtures.MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionTestFixtures.OUTBOX_EVENT_RETENTION;
import static com.crateo.platform.core.retention.RetentionTestFixtures.PROCESSED_EVENT_RETENTION;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;

/**
 * Tests binding and validation of {@code crateo.retention}: defaults when nothing is set (including the whole
 * {@code lock} block), a partly set {@code lock} block, every limit at its edge, and startup failing on any value out
 * of range.
 */
class RetentionPropertiesTest {

    private static final String CUSTOM_CRON = "crateo.retention.cron=0 30 2 * * *";
    private static final String CUSTOM_CRON_VALUE = "0 30 2 * * *";
    private static final String CUSTOM_ZONE = "crateo.retention.zone=UTC";
    private static final String CUSTOM_ZONE_VALUE = "UTC";
    private static final String CUSTOM_OUTBOX = "crateo.retention.outbox-event=14d";
    private static final Duration CUSTOM_OUTBOX_VALUE = Duration.ofDays(14);
    private static final String CUSTOM_BATCH_SIZE = "crateo.retention.batch-size=500";
    private static final int CUSTOM_BATCH_SIZE_VALUE = 500;
    private static final String CUSTOM_LOCK_TTL = "crateo.retention.lock.ttl=2h";
    private static final Duration CUSTOM_LOCK_TTL_VALUE = Duration.ofHours(2);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(Properties.class);

    /**
     * Verifies every setting has its default when nothing is set, including the whole {@code lock} block.
     */
    @Test
    void bindsDefaults() {
        runner.run(context -> {
            RetentionProperties properties = context.getBean(RetentionProperties.class);
            assertThat(properties.cron()).isEqualTo(DEFAULT_RETENTION_CRON);
            assertThat(properties.zone()).isEqualTo(DEFAULT_RETENTION_ZONE);
            assertThat(properties.outboxEvent()).isEqualTo(OUTBOX_EVENT_RETENTION);
            assertThat(properties.processedEvent()).isEqualTo(PROCESSED_EVENT_RETENTION);
            assertThat(properties.idempotencyRecord()).isEqualTo(IDEMPOTENCY_RECORD_RETENTION);
            assertThat(properties.batchSize()).isEqualTo(BATCH_SIZE);
            assertThat(properties.maxBatchesPerRun()).isEqualTo(MAX_BATCHES);
            assertThat(properties.lock()).isEqualTo(
                    new RetentionProperties.Lock(LOCK_TTL, LOCK_ATTEMPTS, LOCK_RETRY_DELAY, LOCK_RETRY_MULTIPLIER));
        });
    }

    /**
     * Verifies set values replace the defaults, and a partly set {@code lock} block keeps the defaults of the rest.
     */
    @Test
    void bindsSetValues() {
        runner.withPropertyValues(CUSTOM_CRON, CUSTOM_ZONE, CUSTOM_OUTBOX, CUSTOM_BATCH_SIZE, CUSTOM_LOCK_TTL)
                .run(context -> {
                    RetentionProperties properties = context.getBean(RetentionProperties.class);
                    assertThat(properties.cron()).isEqualTo(CUSTOM_CRON_VALUE);
                    assertThat(properties.zone()).isEqualTo(CUSTOM_ZONE_VALUE);
                    assertThat(properties.outboxEvent()).isEqualTo(CUSTOM_OUTBOX_VALUE);
                    assertThat(properties.processedEvent()).isEqualTo(PROCESSED_EVENT_RETENTION);
                    assertThat(properties.batchSize()).isEqualTo(CUSTOM_BATCH_SIZE_VALUE);
                    assertThat(properties.lock().ttl()).isEqualTo(CUSTOM_LOCK_TTL_VALUE);
                    assertThat(properties.lock().attempts()).isEqualTo(LOCK_ATTEMPTS);
                    assertThat(properties.lock().retryDelay()).isEqualTo(LOCK_RETRY_DELAY);
                    assertThat(properties.lock().retryMultiplier()).isEqualTo(LOCK_RETRY_MULTIPLIER);
                });
    }

    /**
     * Verifies each limit itself is allowed.
     *
     * @param setting a setting at its limit
     */
    @ParameterizedTest
    @ValueSource(strings = {
        "crateo.retention.outbox-event=1d",
        "crateo.retention.batch-size=1",
        "crateo.retention.batch-size=10000",
        "crateo.retention.max-batches-per-run=1",
        "crateo.retention.lock.ttl=1s",
        "crateo.retention.lock.attempts=1",
        "crateo.retention.lock.attempts=5",
        "crateo.retention.lock.retry-delay=0s",
        "crateo.retention.lock.retry-delay=30s",
        "crateo.retention.lock.retry-multiplier=1.0"
    })
    void acceptsLimits(String setting) {
        runner.withPropertyValues(setting).run(context -> assertThat(context).hasNotFailed());
    }

    /**
     * Verifies startup fails on each value out of range.
     *
     * @param setting a bad setting
     */
    @ParameterizedTest
    @ValueSource(strings = {
        "crateo.retention.cron=not a cron",
        "crateo.retention.cron=",
        "crateo.retention.zone=",
        "crateo.retention.outbox-event=23h",
        "crateo.retention.processed-event=0d",
        "crateo.retention.idempotency-record=-1d",
        "crateo.retention.batch-size=0",
        "crateo.retention.batch-size=10001",
        "crateo.retention.max-batches-per-run=0",
        "crateo.retention.lock.ttl=999ms",
        "crateo.retention.lock.attempts=0",
        "crateo.retention.lock.attempts=6",
        "crateo.retention.lock.retry-delay=-1ms",
        "crateo.retention.lock.retry-delay=31s",
        "crateo.retention.lock.retry-multiplier=0.99"
    })
    void rejectsOutOfRange(String setting) {
        runner.withPropertyValues(setting).run(context -> assertThat(context).hasFailed());
    }

    /**
     * Verifies each table gets its own retention.
     */
    @Test
    void retentionOfEachTable() {
        RetentionProperties properties = RetentionTestFixtures.defaults();

        assertThat(properties.retentionOf(RetainedTable.OUTBOX_EVENT)).isEqualTo(OUTBOX_EVENT_RETENTION);
        assertThat(properties.retentionOf(RetainedTable.PROCESSED_EVENT)).isEqualTo(PROCESSED_EVENT_RETENTION);
        assertThat(properties.retentionOf(RetainedTable.IDEMPOTENCY_RECORD)).isEqualTo(IDEMPOTENCY_RECORD_RETENTION);
    }

    /**
     * Binds {@code crateo.retention}.
     */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RetentionProperties.class)
    static class Properties {
    }
}
