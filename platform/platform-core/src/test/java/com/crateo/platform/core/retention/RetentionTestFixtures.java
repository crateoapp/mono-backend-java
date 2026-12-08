package com.crateo.platform.core.retention;

import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_IDEMPOTENCY_RECORD_RETENTION;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_OUTBOX_EVENT_RETENTION;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_PROCESSED_EVENT_RETENTION;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_CRON;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_LOCK_ATTEMPTS;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_LOCK_RETRY_DELAY;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_LOCK_TTL;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;

import java.time.Duration;
import org.springframework.boot.convert.DurationStyle;

/**
 * Builds {@code RetentionProperties} for the retention tests, from the same default constants the binding uses.
 */
final class RetentionTestFixtures {

    static final Duration OUTBOX_EVENT_RETENTION = duration(DEFAULT_OUTBOX_EVENT_RETENTION);
    static final Duration PROCESSED_EVENT_RETENTION = duration(DEFAULT_PROCESSED_EVENT_RETENTION);
    static final Duration IDEMPOTENCY_RECORD_RETENTION = duration(DEFAULT_IDEMPOTENCY_RECORD_RETENTION);
    static final int BATCH_SIZE = Integer.parseInt(DEFAULT_RETENTION_BATCH_SIZE);
    static final int MAX_BATCHES = Integer.parseInt(DEFAULT_RETENTION_MAX_BATCHES);
    static final Duration LOCK_TTL = duration(DEFAULT_RETENTION_LOCK_TTL);
    static final int LOCK_ATTEMPTS = Integer.parseInt(DEFAULT_RETENTION_LOCK_ATTEMPTS);
    static final Duration LOCK_RETRY_DELAY = duration(DEFAULT_RETENTION_LOCK_RETRY_DELAY);
    static final double LOCK_RETRY_MULTIPLIER = Double.parseDouble(DEFAULT_RETENTION_LOCK_RETRY_MULTIPLIER);

    /**
     * Not instantiable.
     */
    private RetentionTestFixtures() {
    }

    /**
     * Returns the default settings.
     *
     * @return the properties
     */
    static RetentionProperties defaults() {
        return properties(DEFAULT_RETENTION_ZONE, BATCH_SIZE, MAX_BATCHES);
    }

    /**
     * Returns the default settings with another zone.
     *
     * @param zone the zone
     * @return the properties
     */
    static RetentionProperties withZone(String zone) {
        return properties(zone, BATCH_SIZE, MAX_BATCHES);
    }

    /**
     * Returns the default settings with another batch size and cap.
     *
     * @param batchSize  rows per batch
     * @param maxBatches batches per table per run
     * @return the properties
     */
    static RetentionProperties withBatches(int batchSize, int maxBatches) {
        return properties(DEFAULT_RETENTION_ZONE, batchSize, maxBatches);
    }

    /**
     * Returns the default settings with the given zone, batch size and cap.
     *
     * @param zone       the zone
     * @param batchSize  rows per batch
     * @param maxBatches batches per table per run
     * @return the properties
     */
    private static RetentionProperties properties(String zone, int batchSize, int maxBatches) {
        return new RetentionProperties(DEFAULT_RETENTION_CRON, zone, OUTBOX_EVENT_RETENTION,
                PROCESSED_EVENT_RETENTION, IDEMPOTENCY_RECORD_RETENTION, batchSize, maxBatches,
                new RetentionProperties.Lock(LOCK_TTL, LOCK_ATTEMPTS, LOCK_RETRY_DELAY, LOCK_RETRY_MULTIPLIER));
    }

    /**
     * Parses a duration the way the binding does, e.g. {@code 7d}.
     *
     * @param value the text
     * @return the duration
     */
    static Duration duration(String value) {
        return DurationStyle.detectAndParse(value);
    }
}
