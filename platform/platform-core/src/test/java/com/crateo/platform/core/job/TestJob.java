package com.crateo.platform.core.job;

import java.time.Duration;
import java.time.ZoneId;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A {@code CronJob} whose every setting is given, for the registry and run tests. Fields are {@code @Nullable} so a
 * test can hand the registry the bad values a real job might return. {@code key} replaces the default lock key when
 * set.
 *
 * @param name                the job's name
 * @param cron                the cron expression
 * @param zone                the zone
 * @param lockTtl             the lock's TTL
 * @param lockAttempts        the lock attempts
 * @param lockRetryDelay      the first retry delay
 * @param lockRetryMultiplier the retry multiplier
 * @param key                 the lock key, or {@code null} for the default
 * @param work                what the job does
 */
record TestJob(
        @Nullable String name,
        @Nullable String cron,
        @Nullable ZoneId zone,
        @Nullable Duration lockTtl,
        int lockAttempts,
        @Nullable Duration lockRetryDelay,
        double lockRetryMultiplier,
        @Nullable String key,
        Runnable work
) implements CronJob {

    static final String NAME = "TEST_JOB";
    static final String OTHER_NAME = "OTHER_JOB";
    static final String CRON = "0 0 3 * * *";
    static final ZoneId ZONE = ZoneId.of("Africa/Lagos");
    static final Duration TTL = Duration.ofMinutes(5);
    static final int ATTEMPTS = 3;
    static final Duration NO_DELAY = Duration.ZERO;
    static final double MULTIPLIER = 2.0;

    /**
     * Returns a valid job that does nothing.
     *
     * @return the job
     */
    static TestJob valid() {
        return new TestJob(NAME, CRON, ZONE, TTL, ATTEMPTS, NO_DELAY, MULTIPLIER, null, () -> { });
    }

    @Override
    public String lockKey() {
        return Objects.isNull(key) ? CronJob.super.lockKey() : key;
    }

    @Override
    public void run() {
        work.run();
    }

    /**
     * Returns this job with another name.
     *
     * @param newName the name
     * @return the job
     */
    TestJob withName(@Nullable String newName) {
        return new TestJob(newName, cron, zone, lockTtl, lockAttempts, lockRetryDelay, lockRetryMultiplier, key,
                work);
    }

    /**
     * Returns this job with another cron expression.
     *
     * @param newCron the expression
     * @return the job
     */
    TestJob withCron(@Nullable String newCron) {
        return new TestJob(name, newCron, zone, lockTtl, lockAttempts, lockRetryDelay, lockRetryMultiplier, key,
                work);
    }

    /**
     * Returns this job with another lock TTL.
     *
     * @param newTtl the TTL
     * @return the job
     */
    TestJob withTtl(@Nullable Duration newTtl) {
        return new TestJob(name, cron, zone, newTtl, lockAttempts, lockRetryDelay, lockRetryMultiplier, key, work);
    }

    /**
     * Returns this job with another number of lock attempts.
     *
     * @param newAttempts the attempts
     * @return the job
     */
    TestJob withAttempts(int newAttempts) {
        return new TestJob(name, cron, zone, lockTtl, newAttempts, lockRetryDelay, lockRetryMultiplier, key, work);
    }

    /**
     * Returns this job with another first retry delay.
     *
     * @param newDelay the delay
     * @return the job
     */
    TestJob withDelay(@Nullable Duration newDelay) {
        return new TestJob(name, cron, zone, lockTtl, lockAttempts, newDelay, lockRetryMultiplier, key, work);
    }

    /**
     * Returns this job with another retry multiplier.
     *
     * @param newMultiplier the multiplier
     * @return the job
     */
    TestJob withMultiplier(double newMultiplier) {
        return new TestJob(name, cron, zone, lockTtl, lockAttempts, lockRetryDelay, newMultiplier, key, work);
    }

    /**
     * Returns this job with its own lock key.
     *
     * @param newKey the key
     * @return the job
     */
    TestJob withKey(String newKey) {
        return new TestJob(name, cron, zone, lockTtl, lockAttempts, lockRetryDelay, lockRetryMultiplier, newKey,
                work);
    }

    /**
     * Returns this job doing {@code newWork}.
     *
     * @param newWork what the job does
     * @return the job
     */
    TestJob withWork(Runnable newWork) {
        return new TestJob(name, cron, zone, lockTtl, lockAttempts, lockRetryDelay, lockRetryMultiplier, key,
                newWork);
    }
}
