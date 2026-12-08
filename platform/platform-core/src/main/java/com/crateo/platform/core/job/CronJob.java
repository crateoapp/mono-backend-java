package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_KEY_FORMAT;

import java.time.Duration;
import java.time.ZoneId;

/**
 * A job that runs on a cron schedule. Any bean implementing it, in {@code platform-core} or in a module's
 * {@code -core}, is scheduled by {@code CronJobRegistry}; nothing else schedules work.
 *
 * <p>Every app instance schedules every job, and {@code CronJobRegistry} lets only one of them run it at a time:
 * before each run it takes the job's Redis lock ({@code lockKey()}) for {@code lockTtl()}. An instance that finds the
 * lock held skips that run. When Redis can't be reached, it tries {@code lockAttempts()} times in all, waiting
 * {@code lockRetryDelay()} before the first retry and multiplying the wait by {@code lockRetryMultiplier()} each time,
 * then skips the run. A run that outlasts {@code lockTtl()} loses the lock, so another instance may start the job;
 * a job should still make a repeated run harmless.
 *
 * <p>{@code CronJobRegistry} checks every value below at startup and stops startup on the first bad one.
 */
public interface CronJob extends Runnable {

    /**
     * Returns the job's name, used in logs and in its lock key. Must be upper-case SNAKE_CASE and unique among jobs.
     *
     * @return a short, stable name, e.g. {@code RETENTION}
     */
    String name();

    /**
     * Returns when the job runs.
     *
     * @return a Spring cron expression, seconds first, e.g. {@code 0 0 3 * * *}
     */
    String cron();

    /**
     * Returns the time zone {@code cron} is read in.
     *
     * @return the zone, e.g. {@code Africa/Lagos}
     */
    ZoneId zone();

    /**
     * Returns how long a run holds the lock before Redis frees it; longer than the job's slowest run, so the lock
     * outlives the run, and also frees the lock if the instance running the job dies.
     *
     * @return the lock's time to live, at least a second
     */
    Duration lockTtl();

    /**
     * Returns how many times to try to take the lock when Redis fails, counting the first try.
     *
     * @return the attempts, from {@code 1} to {@code 5}
     */
    int lockAttempts();

    /**
     * Returns how long to wait before the first retry after Redis fails. Later waits grow by
     * {@code lockRetryMultiplier()} but never past 30 seconds.
     *
     * @return the delay, from zero to 30 seconds
     */
    Duration lockRetryDelay();

    /**
     * Returns the factor each retry's delay is multiplied by to get the next one.
     *
     * @return the multiplier, at least {@code 1.0}; {@code 1.0} keeps the delay fixed
     */
    double lockRetryMultiplier();

    /**
     * Returns the Redis key of the job's lock, shared by every instance.
     *
     * @return {@code crateo:platform:job:<name>}, e.g. {@code crateo:platform:job:RETENTION}
     */
    default String lockKey() {
        return String.format(JOB_LOCK_KEY_FORMAT, name());
    }
}
