package com.crateo.platform.core.job;

import java.time.Duration;
import java.time.ZoneId;

/**
 * Base for a {@code CronJob} whose schedule and lock settings are fixed when it is built, usually from bound
 * properties. It answers every schedule and lock accessor, so a job only supplies {@code name()} and {@code run()}.
 *
 * <p>It takes plain values rather than a properties type, so this package depends on no module or feature that
 * schedules jobs through it.
 */
public abstract class ScheduledCronJob implements CronJob {

    private final String cron;
    private final ZoneId zone;
    private final Duration lockTtl;
    private final int lockAttempts;
    private final Duration lockRetryDelay;
    private final double lockRetryMultiplier;

    /**
     * Fixes the job's schedule and lock settings.
     *
     * @param cron                the Spring cron expression
     * @param zone                the time zone {@code cron} is read in
     * @param lockTtl             how long a run holds the lock
     * @param lockAttempts        tries to take the lock when Redis fails, counting the first
     * @param lockRetryDelay      the wait before the first retry
     * @param lockRetryMultiplier what each wait is multiplied by to get the next
     */
    protected ScheduledCronJob(
            String cron,
            ZoneId zone,
            Duration lockTtl,
            int lockAttempts,
            Duration lockRetryDelay,
            double lockRetryMultiplier
    ) {
        this.cron = cron;
        this.zone = zone;
        this.lockTtl = lockTtl;
        this.lockAttempts = lockAttempts;
        this.lockRetryDelay = lockRetryDelay;
        this.lockRetryMultiplier = lockRetryMultiplier;
    }

    @Override
    public final String cron() {
        return cron;
    }

    @Override
    public final ZoneId zone() {
        return zone;
    }

    @Override
    public final Duration lockTtl() {
        return lockTtl;
    }

    @Override
    public final int lockAttempts() {
        return lockAttempts;
    }

    @Override
    public final Duration lockRetryDelay() {
        return lockRetryDelay;
    }

    @Override
    public final double lockRetryMultiplier() {
        return lockRetryMultiplier;
    }
}
