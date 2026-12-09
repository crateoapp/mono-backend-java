package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.FIRST_LOCK_ATTEMPT;
import static com.crateo.platform.core.job.JobConstants.MAX_JOB_LOCK_RETRY_DELAY;

import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

/**
 * One job's scheduled runs, each run only by the instance that takes the job's Redis lock. A run takes the lock,
 * retrying with exponential backoff while Redis fails, runs the job, logs its start, end and duration or its failure,
 * and releases the lock. It never throws, so a failure names the job and the next scheduled run happens either way.
 *
 * <p>Skips the run, with a log line saying why, when another instance holds the lock, when Redis still fails after the
 * last attempt, or when the thread is interrupted while waiting to retry. Built by {@code CronJobRegistry} after it
 * has checked the job's settings, so they are read once here and not checked again.
 */
final class LockedJobRun implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(LockedJobRun.class);

    private final CronJob cronJob;
    private final RedisJobLock redisJobLock;
    private final String name;
    private final String key;
    private final Duration ttl;
    private final int attempts;
    private final Duration firstRetryDelay;
    private final double retryMultiplier;

    /**
     * Wraps {@code cronJob}, reading its name and lock settings once.
     *
     * @param cronJob      the job, already checked by {@code CronJobRegistry}
     * @param redisJobLock the Redis lock
     */
    LockedJobRun(CronJob cronJob, RedisJobLock redisJobLock) {
        this.cronJob = cronJob;
        this.redisJobLock = redisJobLock;
        this.name = cronJob.name();
        this.key = cronJob.lockKey();
        this.ttl = cronJob.lockTtl();
        this.attempts = cronJob.lockAttempts();
        this.firstRetryDelay = cronJob.lockRetryDelay();
        this.retryMultiplier = cronJob.lockRetryMultiplier();
    }

    /**
     * Runs the job if this instance takes its lock, then releases the lock.
     */
    @Override
    public void run() {
        acquire().ifPresent(this::runHolding);
    }

    /**
     * Takes the job's lock, logging the key and TTL at {@code DEBUG} when it does, and why when it can't: held by
     * another instance, Redis still failing after the last attempt, or interrupted while waiting to retry. An
     * interrupt is restored on the thread.
     *
     * @return this run's lock token, or empty when the run is skipped
     */
    private Optional<String> acquire() {
        try {
            Optional<String> token = acquireWithRetries();
            if (token.isPresent()) {
                log.debug("Took lock {} for job {} for up to {}", key, name, ttl);
            } else {
                log.info("Skipped job {}: another instance is running it", name);
            }
            return token;
        } catch (DataAccessException e) {
            log.error("Skipped job {}: could not take its lock after {} attempts", name, attempts, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Skipped job {}: interrupted while waiting to retry its lock", name);
        }
        return Optional.empty();
    }

    /**
     * Tries to take the lock up to {@code attempts} times, at most {@code MAX_JOB_LOCK_ATTEMPTS}. After a Redis
     * failure it waits, starting at {@code firstRetryDelay} and multiplying the wait by {@code retryMultiplier} each
     * time up to {@code MAX_JOB_LOCK_RETRY_DELAY}, then tries again. Only a Redis failure is retried; a lock held by
     * another instance is an answer, not a failure.
     *
     * @return this run's lock token, or empty when another instance holds the lock
     * @throws DataAccessException  when the last attempt fails too
     * @throws InterruptedException when the thread is interrupted while waiting to retry
     */
    private Optional<String> acquireWithRetries() throws InterruptedException {
        Duration delay = firstRetryDelay;
        for (int attempt = FIRST_LOCK_ATTEMPT; attempt < attempts; attempt++) {
            try {
                return redisJobLock.tryAcquire(key, ttl);
            } catch (DataAccessException e) {
                log.warn("Could not take the lock of job {} (attempt {} of {}), retrying in {}: {}", name, attempt,
                        attempts, delay, e.getMessage());
                Thread.sleep(delay);
                delay = nextDelay(delay, retryMultiplier);
            }
        }
        return redisJobLock.tryAcquire(key, ttl);
    }

    /**
     * Returns the wait before the retry after {@code delay}'s. Package-private and static so the cap can be tested
     * without waiting for it.
     *
     * @param delay      the last wait
     * @param multiplier what {@code delay} is multiplied by
     * @return {@code delay} times {@code multiplier}, at most {@code MAX_JOB_LOCK_RETRY_DELAY}
     */
    static Duration nextDelay(Duration delay, double multiplier) {
        Duration next = Duration.ofNanos(Math.round(delay.toNanos() * multiplier));
        return next.compareTo(MAX_JOB_LOCK_RETRY_DELAY) > 0 ? MAX_JOB_LOCK_RETRY_DELAY : next;
    }

    /**
     * Runs the job while holding the lock, and releases the lock afterwards, even when the job fails.
     *
     * @param token this run's lock token
     */
    private void runHolding(String token) {
        try {
            runLogged();
        } finally {
            release(token);
        }
    }

    /**
     * Runs the job, logging its start, end and duration, or its failure. A failure is logged rather than thrown, so
     * it names the job.
     */
    private void runLogged() {
        long start = System.nanoTime();
        log.info("Started job {}", name);
        try {
            cronJob.run();
            log.atInfo().setMessage("Finished job {} in {}")
                    .addArgument(name).addArgument(() -> elapsedSince(start))
                    .log();
        } catch (RuntimeException e) {
            log.atError().setMessage("Job {} failed after {}")
                    .addArgument(name).addArgument(() -> elapsedSince(start)).setCause(e)
                    .log();
        }
    }

    /**
     * Releases the lock, logging it at {@code DEBUG}. A lock that no longer holds {@code token} means the run outlasted
     * {@code ttl}; a Redis failure is logged, and the lock frees itself when {@code ttl} ends.
     *
     * @param token this run's lock token
     */
    private void release(String token) {
        try {
            if (redisJobLock.release(key, token)) {
                log.debug("Released lock {} of job {}", key, name);
            } else {
                log.warn("Job {} outlasted its lock TTL of {}; another instance may have run it too", name, ttl);
            }
        } catch (DataAccessException e) {
            log.warn("Could not release the lock of job {}; it expires within {}", name, ttl, e);
        }
    }

    /**
     * Returns the time since {@code start}.
     *
     * @param start a {@code System.nanoTime()} reading
     * @return the elapsed time
     */
    private static Duration elapsedSince(long start) {
        return Duration.ofNanos(System.nanoTime() - start);
    }
}
