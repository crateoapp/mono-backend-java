package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.MAX_JOB_LOCK_RETRY_DELAY;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_ATTEMPTS;
import static com.crateo.platform.core.job.JobConstants.MIN_JOB_LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.job.TestJob.MULTIPLIER;
import static com.crateo.platform.core.job.TestJob.TTL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;

/**
 * Tests {@code LockedJobRun} with a mocked lock: the job runs only while this instance holds the lock, Redis failures
 * are retried with a growing, capped delay, every skip and failure is logged rather than thrown, and the lock is
 * released after the run whatever happens.
 */
class LockedJobRunTest {

    private static final String TOKEN = "token";
    private static final String REDIS_DOWN = "Redis is down";
    private static final int TWO_FAILURES = 2;
    private static final Duration RETRY_DELAY = Duration.ofMillis(10);
    private static final Duration SLEEP_ON_INTERRUPT = Duration.ofSeconds(1);
    private static final Duration ONE_SECOND = Duration.ofSeconds(1);
    private static final Duration TWO_SECONDS = Duration.ofSeconds(2);
    private static final Duration NEAR_CAP = Duration.ofSeconds(20);

    private final RedisJobLock redisJobLock = mock(RedisJobLock.class);
    private final AtomicInteger runs = new AtomicInteger();
    private final TestJob job = TestJob.valid().withWork(runs::incrementAndGet);

    /**
     * Clears an interrupt a test left on the thread, so it can't leak into the next test.
     */
    @AfterEach
    void clearInterrupt() {
        Thread.interrupted();
    }

    /**
     * Verifies the job runs once when the lock is taken, and the lock is then released with the run's token.
     */
    @Test
    void runsAndReleasesWhenLockIsTaken() {
        when(redisJobLock.tryAcquire(job.lockKey(), TTL)).thenReturn(Optional.of(TOKEN));
        when(redisJobLock.release(job.lockKey(), TOKEN)).thenReturn(true);

        new LockedJobRun(job, redisJobLock).run();

        assertThat(runs).hasValue(1);
        verify(redisJobLock).release(job.lockKey(), TOKEN);
    }

    /**
     * Verifies the run is skipped, without retrying or releasing, when another instance holds the lock.
     */
    @Test
    void skipsWhenAnotherInstanceHoldsLock() {
        when(redisJobLock.tryAcquire(job.lockKey(), TTL)).thenReturn(Optional.empty());

        new LockedJobRun(job, redisJobLock).run();

        assertThat(runs).hasValue(0);
        verify(redisJobLock, times(1)).tryAcquire(job.lockKey(), TTL);
        verify(redisJobLock, never()).release(anyString(), anyString());
    }

    /**
     * Verifies Redis failures are retried until an attempt takes the lock, and the job then runs.
     */
    @Test
    void retriesRedisFailuresUntilLockIsTaken() {
        when(redisJobLock.tryAcquire(job.lockKey(), TTL)).thenThrow(redisDown(), redisDown())
                .thenReturn(Optional.of(TOKEN));

        new LockedJobRun(job, redisJobLock).run();

        assertThat(runs).hasValue(1);
        verify(redisJobLock, times(TestJob.ATTEMPTS)).tryAcquire(job.lockKey(), TTL);
    }

    /**
     * Verifies the run is skipped, without throwing, when every attempt fails.
     */
    @Test
    void skipsWhenEveryAttemptFails() {
        when(redisJobLock.tryAcquire(job.lockKey(), TTL)).thenThrow(redisDown());

        assertThatNoException().isThrownBy(() -> new LockedJobRun(job, redisJobLock).run());

        assertThat(runs).hasValue(0);
        verify(redisJobLock, times(TestJob.ATTEMPTS)).tryAcquire(job.lockKey(), TTL);
        verify(redisJobLock, never()).release(anyString(), anyString());
    }

    /**
     * Verifies a single allowed attempt is not retried.
     */
    @Test
    void singleAttemptIsNotRetried() {
        TestJob once = job.withAttempts(MIN_JOB_LOCK_ATTEMPTS);
        when(redisJobLock.tryAcquire(once.lockKey(), TTL)).thenThrow(redisDown());

        new LockedJobRun(once, redisJobLock).run();

        assertThat(runs).hasValue(0);
        verify(redisJobLock, times(MIN_JOB_LOCK_ATTEMPTS)).tryAcquire(once.lockKey(), TTL);
    }

    /**
     * Verifies retries wait: two failures with a 10 ms delay doubled take at least 30 ms before the job runs.
     */
    @Test
    void waitsBetweenRetries() {
        TestJob delayed = job.withDelay(RETRY_DELAY);
        when(redisJobLock.tryAcquire(delayed.lockKey(), TTL)).thenThrow(redisDown(), redisDown())
                .thenReturn(Optional.of(TOKEN));
        Duration expected = RETRY_DELAY.plus(RETRY_DELAY.multipliedBy((long) MULTIPLIER));

        long start = System.nanoTime();
        new LockedJobRun(delayed, redisJobLock).run();

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(expected);
        assertThat(runs).hasValue(1);
        verify(redisJobLock, times(TWO_FAILURES + 1)).tryAcquire(delayed.lockKey(), TTL);
    }

    /**
     * Verifies an interrupt while waiting to retry skips the run and stays set on the thread.
     */
    @Test
    void interruptWhileWaitingSkipsAndKeepsInterrupt() {
        TestJob delayed = job.withDelay(SLEEP_ON_INTERRUPT);
        when(redisJobLock.tryAcquire(delayed.lockKey(), TTL)).thenThrow(redisDown());
        Thread.currentThread().interrupt();

        new LockedJobRun(delayed, redisJobLock).run();

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        assertThat(runs).hasValue(0);
        verify(redisJobLock, times(1)).tryAcquire(delayed.lockKey(), TTL);
    }

    /**
     * Verifies a failing job is logged, not thrown, and the lock is still released.
     */
    @Test
    void failingJobStillReleasesLock() {
        TestJob failing = job.withWork(() -> {
            throw new IllegalStateException(REDIS_DOWN);
        });
        when(redisJobLock.tryAcquire(failing.lockKey(), TTL)).thenReturn(Optional.of(TOKEN));

        assertThatNoException().isThrownBy(() -> new LockedJobRun(failing, redisJobLock).run());

        verify(redisJobLock).release(failing.lockKey(), TOKEN);
    }

    /**
     * Verifies a lock that expired during the run (release finds another token) is logged, not thrown.
     */
    @Test
    void expiredLockOnReleaseIsNotThrown() {
        when(redisJobLock.tryAcquire(job.lockKey(), TTL)).thenReturn(Optional.of(TOKEN));
        when(redisJobLock.release(job.lockKey(), TOKEN)).thenReturn(false);

        assertThatNoException().isThrownBy(() -> new LockedJobRun(job, redisJobLock).run());

        assertThat(runs).hasValue(1);
    }

    /**
     * Verifies a Redis failure on release is logged, not thrown; the TTL frees the lock.
     */
    @Test
    void releaseFailureIsNotThrown() {
        when(redisJobLock.tryAcquire(job.lockKey(), TTL)).thenReturn(Optional.of(TOKEN));
        when(redisJobLock.release(job.lockKey(), TOKEN)).thenThrow(redisDown());

        assertThatNoException().isThrownBy(() -> new LockedJobRun(job, redisJobLock).run());

        assertThat(runs).hasValue(1);
    }

    /**
     * Verifies each delay is the last one times the multiplier.
     */
    @Test
    void nextDelayMultiplies() {
        assertThat(LockedJobRun.nextDelay(ONE_SECOND, MULTIPLIER)).isEqualTo(TWO_SECONDS);
        assertThat(LockedJobRun.nextDelay(ONE_SECOND, MIN_JOB_LOCK_RETRY_MULTIPLIER)).isEqualTo(ONE_SECOND);
        assertThat(LockedJobRun.nextDelay(Duration.ZERO, MULTIPLIER)).isEqualTo(Duration.ZERO);
    }

    /**
     * Verifies no delay grows past the cap, even with a huge multiplier.
     */
    @Test
    void nextDelayStopsAtCap() {
        assertThat(LockedJobRun.nextDelay(NEAR_CAP, MULTIPLIER)).isEqualTo(MAX_JOB_LOCK_RETRY_DELAY);
        assertThat(LockedJobRun.nextDelay(MAX_JOB_LOCK_RETRY_DELAY, MULTIPLIER)).isEqualTo(MAX_JOB_LOCK_RETRY_DELAY);
        assertThat(LockedJobRun.nextDelay(ONE_SECOND, Double.MAX_VALUE)).isEqualTo(MAX_JOB_LOCK_RETRY_DELAY);
    }

    /**
     * Returns a Redis failure.
     *
     * @return the exception
     */
    private static RedisConnectionFailureException redisDown() {
        return new RedisConnectionFailureException(REDIS_DOWN);
    }
}
