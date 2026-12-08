package com.crateo.platform.core.retention;

import static com.crateo.platform.core.CoreConstants.FIELD_CLEANERS;
import static com.crateo.platform.core.CoreConstants.FIELD_PROPERTIES;
import static com.crateo.platform.core.CoreConstants.RETENTION_JOB_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.job.CronJob;
import jakarta.validation.constraints.NotNull;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

/**
 * The nightly retention run, scheduled by {@code CronJobRegistry} on {@code crateo.retention.cron}: asks every
 * module's {@code RetentionCleaner} in turn to delete its expired records. One module's failure is logged and does not
 * stop the others; the next run tries it again. {@code CronJobRegistry} lets one instance at a time run it, using the
 * lock settings from {@code crateo.retention.lock}.
 *
 * <p>A class, not a record: it is a service, and a record would expose its cleaners and settings through accessors
 * and give it meaningless {@code equals} and {@code toString}.
 */
public class RetentionJob implements CronJob {

    private static final Logger log = LoggerFactory.getLogger(RetentionJob.class);

    private final List<RetentionCleaner> cleaners;
    private final String cron;
    private final ZoneId zone;
    private final RetentionProperties.Lock lock;

    /**
     * Creates the job.
     *
     * @param cleaners   one cleaner per module that has a retained table
     * @param properties the bound {@code crateo.retention} settings, for the schedule and the lock
     * @throws CrateoException   with {@code COMMON_VALIDATION_FAILED} when {@code cleaners} or {@code properties} is
     *                           null
     * @throws DateTimeException when {@code properties.zone()} is not a valid time zone
     */
    public RetentionJob(@NotNull List<RetentionCleaner> cleaners, @NotNull RetentionProperties properties) {
        Guards.requireNonNull(cleaners, FIELD_CLEANERS);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        this.cleaners = List.copyOf(cleaners);
        this.cron = properties.cron();
        this.zone = ZoneId.of(properties.zone());
        this.lock = properties.lock();
    }

    /**
     * Returns the cleaners this job runs.
     *
     * @return the cleaners, unmodifiable
     */
    public List<RetentionCleaner> cleaners() {
        return cleaners;
    }

    @Override
    public String name() {
        return RETENTION_JOB_NAME;
    }

    @Override
    public String cron() {
        return cron;
    }

    @Override
    public ZoneId zone() {
        return zone;
    }

    @Override
    public Duration lockTtl() {
        return lock.ttl();
    }

    @Override
    public int lockAttempts() {
        return lock.attempts();
    }

    @Override
    public Duration lockRetryDelay() {
        return lock.retryDelay();
    }

    @Override
    public double lockRetryMultiplier() {
        return lock.retryMultiplier();
    }

    /**
     * Runs every module's cleaner.
     */
    @Override
    public void run() {
        cleaners.forEach(RetentionJob::purge);
    }

    /**
     * Runs one module's cleaner, logging a database failure instead of letting it stop the other modules.
     *
     * @param cleaner the module's cleaner
     */
    private static void purge(RetentionCleaner cleaner) {
        try {
            cleaner.purge();
        } catch (DataAccessException e) {
            log.error("Retention cleanup of {} failed; the next run retries it", cleaner.module(), e);
        }
    }
}
