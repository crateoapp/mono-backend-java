package com.crateo.platform.core.retention;

import static com.crateo.platform.core.job.JobConstants.MAX_JOB_LOCK_ATTEMPTS;
import static com.crateo.platform.core.job.JobConstants.MAX_JOB_LOCK_RETRY_DELAY_SECONDS;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_ATTEMPTS;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_RETRY_MULTIPLIER_TEXT;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_TTL_SECONDS;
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
import static com.crateo.platform.core.retention.RetentionConstants.MAX_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_BATCH_SIZE;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_DAYS;
import static com.crateo.platform.core.retention.RetentionConstants.MIN_RETENTION_MAX_BATCHES;
import static com.crateo.platform.core.retention.RetentionConstants.RETENTION_PROPERTIES_PREFIX;

import com.crateo.platform.core.job.ValidCron;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How long platform records are kept, and how the nightly job deletes them, bound from {@code crateo.retention}.
 * Validated at startup; every retention is at least a day, so a typo can't delete records still in use.
 *
 * @param cron              when the job runs, as a Spring cron expression (seconds first)
 * @param zone              the time zone of {@code cron}
 * @param outboxEvent       how long published events are kept
 * @param processedEvent    how long markers of handled events are kept; longer than Kafka's topic retention
 * @param idempotencyRecord how long first results of commands are kept; longer than any client retries a command
 * @param batchSize         rows deleted per statement, each in its own short transaction
 * @param maxBatchesPerRun  batches per table per run; a larger backlog continues on the next run
 * @param lock              the job's Redis lock, which lets one instance at a time run it
 */
@Validated
@ConfigurationProperties(prefix = RETENTION_PROPERTIES_PREFIX)
public record RetentionProperties(

        @NotBlank
        @ValidCron
        @DefaultValue(DEFAULT_RETENTION_CRON)
        String cron,

        @NotBlank
        @DefaultValue(DEFAULT_RETENTION_ZONE)
        String zone,

        @NotNull
        @DurationMin(days = MIN_RETENTION_DAYS)
        @DefaultValue(DEFAULT_OUTBOX_EVENT_RETENTION)
        Duration outboxEvent,

        @NotNull
        @DurationMin(days = MIN_RETENTION_DAYS)
        @DefaultValue(DEFAULT_PROCESSED_EVENT_RETENTION)
        Duration processedEvent,

        @NotNull
        @DurationMin(days = MIN_RETENTION_DAYS)
        @DefaultValue(DEFAULT_IDEMPOTENCY_RECORD_RETENTION)
        Duration idempotencyRecord,

        @Min(MIN_RETENTION_BATCH_SIZE)
        @Max(MAX_RETENTION_BATCH_SIZE)
        @DefaultValue(DEFAULT_RETENTION_BATCH_SIZE)
        int batchSize,

        @Min(MIN_RETENTION_MAX_BATCHES)
        @DefaultValue(DEFAULT_RETENTION_MAX_BATCHES)
        int maxBatchesPerRun,

        @DefaultValue @NotNull @Valid
        Lock lock
) {

    /**
     * The retention job's Redis lock, bound from {@code crateo.retention.lock}. {@code CronJobRegistry} checks the
     * same ranges again at startup, for every job.
     *
     * @param ttl             how long a run holds the lock; longer than the slowest run
     * @param attempts        tries to take the lock when Redis fails, counting the first; at most five
     * @param retryDelay      the wait before the first retry; at most 30 seconds
     * @param retryMultiplier what each wait is multiplied by to get the next; no wait grows past 30 seconds
     */
    public record Lock(

            @NotNull
            @DefaultValue(DEFAULT_RETENTION_LOCK_TTL)
            @DurationMin(seconds = MIN_JOB_LOCK_TTL_SECONDS)
            Duration ttl,

            @Min(MIN_JOB_LOCK_ATTEMPTS)
            @Max(MAX_JOB_LOCK_ATTEMPTS)
            @DefaultValue(DEFAULT_RETENTION_LOCK_ATTEMPTS)
            int attempts,

            @DurationMin
            @DefaultValue(DEFAULT_RETENTION_LOCK_RETRY_DELAY) @NotNull
            @DurationMax(seconds = MAX_JOB_LOCK_RETRY_DELAY_SECONDS)
            Duration retryDelay,

            @DecimalMin(MIN_JOB_LOCK_RETRY_MULTIPLIER_TEXT)
            @DefaultValue(DEFAULT_RETENTION_LOCK_RETRY_MULTIPLIER)
            double retryMultiplier
    ) {
    }

    /**
     * Returns how long rows of {@code table} are kept.
     *
     * @param table the table
     * @return the retention
     */
    public Duration retentionOf(@NotNull RetainedTable table) {
        return switch (table) {
            case OUTBOX_EVENT -> outboxEvent;
            case PROCESSED_EVENT -> processedEvent;
            case IDEMPOTENCY_RECORD -> idempotencyRecord;
        };
    }
}
