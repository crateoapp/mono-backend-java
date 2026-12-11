package com.crateo.notification.core.config;

import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_EXECUTOR_AWAIT_TERMINATION;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_EXECUTOR_CORE_POOL_SIZE;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_EXECUTOR_MAX_POOL_SIZE;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_EXECUTOR_QUEUE_CAPACITY;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_FROM_ADDRESS;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_FROM_NAME;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_LEASE;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_BATCH_SIZE;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_CRON;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_DELAY_1;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_DELAY_2;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_DELAY_3;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_DELAY_4;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_MAX_BATCHES;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_ZONE;
import static com.crateo.notification.core.constant.EmailConstants.MAX_EMAIL_RETRY_BATCH_SIZE;
import static com.crateo.notification.core.constant.EmailConstants.MIN_EMAIL_EXECUTOR_QUEUE_CAPACITY;
import static com.crateo.notification.core.constant.EmailConstants.MIN_EMAIL_EXECUTOR_THREADS;
import static com.crateo.notification.core.constant.EmailConstants.MIN_EMAIL_LEASE_SECONDS;
import static com.crateo.notification.core.constant.EmailConstants.MIN_EMAIL_RETRY_BATCH_SIZE;
import static com.crateo.notification.core.constant.EmailConstants.MIN_EMAIL_RETRY_DELAY_SECONDS;
import static com.crateo.notification.core.constant.EmailConstants.MIN_EMAIL_RETRY_MAX_BATCHES;
import static com.crateo.notification.core.constant.NotificationConstants.NOTIFICATION_PROPERTIES_PREFIX;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.platform.core.job.ValidCron;
import com.crateo.platform.core.retention.RetentionProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The notification module's settings, bound from {@code crateo.notification} and validated at startup, so a bad value
 * stops the app instead of failing later.
 *
 * @param email how emails are sent and retried
 */
@Validated
@ConfigurationProperties(prefix = NOTIFICATION_PROPERTIES_PREFIX)
public record NotificationProperties(@DefaultValue @Valid @NotNull Email email) {

    /**
     * How emails are sent and retried.
     *
     * @param fromAddress the sender's address, e.g. {@code no-reply@crateo.app}; SES must have its domain verified
     * @param fromName    the sender's display name
     * @param lease       how long a sender holds a claimed email before it is due again; longer than the SMTP
     *                    connection, read and write timeouts added together, or a slow send could be sent twice
     * @param retryDelays the waits before each retry: an email is tried once, then once more after each wait, then
     *                    marked failed
     * @param executor    the threads that send emails after commit
     * @param retry       the job that sends emails the executor did not
     */
    public record Email(
            @DefaultValue(DEFAULT_EMAIL_FROM_ADDRESS) @NotBlank @Size(max = MAX_EMAIL_LENGTH)
            @Pattern(regexp = EMAIL_REGEX) String fromAddress,
            @DefaultValue(DEFAULT_EMAIL_FROM_NAME) @NotBlank String fromName,
            @DefaultValue(DEFAULT_EMAIL_LEASE) @NotNull @DurationMin(seconds = MIN_EMAIL_LEASE_SECONDS) Duration lease,
            @DefaultValue({DEFAULT_EMAIL_RETRY_DELAY_1, DEFAULT_EMAIL_RETRY_DELAY_2, DEFAULT_EMAIL_RETRY_DELAY_3,
                    DEFAULT_EMAIL_RETRY_DELAY_4})
            @NotEmpty List<@NotNull @DurationMin(seconds = MIN_EMAIL_RETRY_DELAY_SECONDS) Duration> retryDelays,
            @DefaultValue @Valid @NotNull Executor executor,
            @DefaultValue @Valid @NotNull Retry retry
    ) {

        /**
         * Returns how many times an email is tried in all: once, then once per retry delay.
         *
         * @return {@code retryDelays} plus one
         */
        public int maxAttempts() {
            return retryDelays.size() + 1;
        }
    }

    /**
     * The bounded pool that sends emails after commit. When its queue is full, an email waits for the retry job.
     *
     * @param corePoolSize     threads kept running
     * @param maxPoolSize      most threads, used once the queue is full
     * @param queueCapacity    emails waiting for a thread
     * @param awaitTermination how long shutdown waits for queued sends; any left over are sent by the retry job
     */
    public record Executor(
            @DefaultValue(DEFAULT_EMAIL_EXECUTOR_CORE_POOL_SIZE) @Min(MIN_EMAIL_EXECUTOR_THREADS) int corePoolSize,
            @DefaultValue(DEFAULT_EMAIL_EXECUTOR_MAX_POOL_SIZE) @Min(MIN_EMAIL_EXECUTOR_THREADS) int maxPoolSize,
            @DefaultValue(DEFAULT_EMAIL_EXECUTOR_QUEUE_CAPACITY) @Min(MIN_EMAIL_EXECUTOR_QUEUE_CAPACITY)
            int queueCapacity,
            @DefaultValue(DEFAULT_EMAIL_EXECUTOR_AWAIT_TERMINATION) @NotNull @DurationMin Duration awaitTermination
    ) {
    }

    /**
     * The job that sends every due email: retries after a failure, and emails the executor rejected, or lost when an
     * instance stopped.
     *
     * @param cron             when it runs, seconds first
     * @param zone             the time zone {@code cron} is read in
     * @param batchSize        emails claimed per batch
     * @param maxBatchesPerRun batches per run; whatever is left waits for the next run
     * @param lock             the Redis lock that lets one instance run it at a time
     */
    public record Retry(
            @DefaultValue(DEFAULT_EMAIL_RETRY_CRON) @NotBlank @ValidCron String cron,
            @DefaultValue(DEFAULT_EMAIL_RETRY_ZONE) @NotBlank String zone,
            @DefaultValue(DEFAULT_EMAIL_RETRY_BATCH_SIZE) @Min(MIN_EMAIL_RETRY_BATCH_SIZE)
            @Max(MAX_EMAIL_RETRY_BATCH_SIZE) int batchSize,
            @DefaultValue(DEFAULT_EMAIL_RETRY_MAX_BATCHES) @Min(MIN_EMAIL_RETRY_MAX_BATCHES) int maxBatchesPerRun,
            @DefaultValue @Valid @NotNull RetentionProperties.Lock lock
    ) {
    }
}
