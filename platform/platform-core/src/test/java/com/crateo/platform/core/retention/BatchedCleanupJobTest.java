package com.crateo.platform.core.retention;

import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_ATTEMPTS;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_DELAY;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_TTL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DateTimeException;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

/**
 * Unit tests for {@code BatchedCleanupJob}: the schedule and lock it takes from {@code CleanupSettings}, and
 * {@code purge}, which runs batches until one comes back short or {@code max-batches-per-run} is reached, and turns a
 * database failure into a log line that ends only that task.
 */
class BatchedCleanupJobTest {

    private static final String JOB_NAME = "TEST_CLEANUP";
    private static final String CRON = "0 15 4 * * *";
    private static final String ZONE = "Africa/Lagos";
    private static final String BAD_ZONE = "Not/A_Zone";
    private static final String FIRST_TASK = "first task";
    private static final String SECOND_TASK = "second task";
    private static final String DATABASE_DOWN = "database down";
    private static final int BATCH_SIZE = 100;
    private static final int SHORT_BATCH = 40;
    private static final int NO_ROWS = 0;
    private static final int MAX_BATCHES = 3;
    private static final RetentionProperties.Lock LOCK =
            new RetentionProperties.Lock(LOCK_TTL, LOCK_ATTEMPTS, LOCK_RETRY_DELAY, LOCK_RETRY_MULTIPLIER);

    private final BatchStep batchStep = mock(BatchStep.class);
    private final BatchStep secondBatchStep = mock(BatchStep.class);
    private final TestCleanupJob testCleanupJob = new TestCleanupJob(new Settings(CRON, ZONE, BATCH_SIZE,
            MAX_BATCHES, LOCK));

    /**
     * Verifies the schedule and every lock setting come from {@code CleanupSettings}.
     */
    @Test
    void takesScheduleAndLockFromSettings() {
        assertThat(testCleanupJob.cron()).isEqualTo(CRON);
        assertThat(testCleanupJob.zone()).isEqualTo(ZoneId.of(ZONE));
        assertThat(testCleanupJob.lockTtl()).isEqualTo(LOCK_TTL);
        assertThat(testCleanupJob.lockAttempts()).isEqualTo(LOCK_ATTEMPTS);
        assertThat(testCleanupJob.lockRetryDelay()).isEqualTo(LOCK_RETRY_DELAY);
        assertThat(testCleanupJob.lockRetryMultiplier()).isEqualTo(LOCK_RETRY_MULTIPLIER);
    }

    /**
     * Verifies a zone that is not a valid time zone fails the job's construction, and so the app's startup.
     */
    @Test
    void rejectsBadZone() {
        Settings settings = new Settings(CRON, BAD_ZONE, BATCH_SIZE, MAX_BATCHES, LOCK);

        assertThatThrownBy(() -> new TestCleanupJob(settings)).isInstanceOf(DateTimeException.class);
    }

    /**
     * Verifies a full batch is followed by another, each asking for {@code batch-size} rows, and a short batch ends
     * the task.
     */
    @Test
    void stopsAfterAShortBatch() {
        when(batchStep.apply(BATCH_SIZE)).thenReturn(BATCH_SIZE, SHORT_BATCH);

        testCleanupJob.run();

        verify(batchStep, times(2)).apply(BATCH_SIZE);
    }

    /**
     * Verifies a first batch that changes nothing ends the task at once.
     */
    @Test
    void stopsWhenNothingIsLeft() {
        when(batchStep.apply(BATCH_SIZE)).thenReturn(NO_ROWS);

        testCleanupJob.purge(FIRST_TASK, batchStep);

        verify(batchStep, times(1)).apply(BATCH_SIZE);
    }

    /**
     * Verifies a task that keeps finding full batches stops at {@code max-batches-per-run}; the rest waits for the
     * next run.
     */
    @Test
    void stopsAtMaxBatches() {
        when(batchStep.apply(BATCH_SIZE)).thenReturn(BATCH_SIZE);

        testCleanupJob.purge(FIRST_TASK, batchStep);

        verify(batchStep, times(MAX_BATCHES)).apply(BATCH_SIZE);
    }

    /**
     * Verifies a database failure after a full batch ends the task without another batch and without reaching the
     * caller, so the scheduler sees a run that finished.
     */
    @Test
    void failureEndsTheTaskQuietly() {
        when(batchStep.apply(BATCH_SIZE)).thenReturn(BATCH_SIZE).thenThrow(new QueryTimeoutException(DATABASE_DOWN));

        assertThatCode(() -> testCleanupJob.purge(FIRST_TASK, batchStep)).doesNotThrowAnyException();
        verify(batchStep, times(2)).apply(BATCH_SIZE);
    }

    /**
     * Verifies a failure in one task does not stop the next task of the same run.
     */
    @Test
    void failureInOneTaskDoesNotStopTheNext() {
        when(batchStep.apply(BATCH_SIZE)).thenThrow(new QueryTimeoutException(DATABASE_DOWN));
        when(secondBatchStep.apply(BATCH_SIZE)).thenReturn(SHORT_BATCH);

        testCleanupJob.purge(FIRST_TASK, batchStep);
        testCleanupJob.purge(SECOND_TASK, secondBatchStep);

        verify(secondBatchStep).apply(BATCH_SIZE);
    }

    /**
     * Verifies a failure that is not a database one, i.e. a bug, is not swallowed.
     */
    @Test
    void otherFailuresReachTheCaller() {
        when(batchStep.apply(BATCH_SIZE)).thenThrow(new IllegalStateException(DATABASE_DOWN));

        assertThatThrownBy(() -> testCleanupJob.purge(FIRST_TASK, batchStep))
                .isInstanceOf(IllegalStateException.class);
    }

    /**
     * Cleanup settings built directly, as a module's bound properties record would be.
     *
     * @param cron             when the job runs
     * @param zone             the time zone of {@code cron}
     * @param batchSize        rows per batch
     * @param maxBatchesPerRun batches per task per run
     * @param lock             the job's lock settings
     */
    private record Settings(String cron, String zone, int batchSize, int maxBatchesPerRun,
                            RetentionProperties.Lock lock) implements CleanupSettings {
    }

    /**
     * The smallest concrete job: a name, and a run with one task over {@code batchStep}, as a module's job would.
     */
    private final class TestCleanupJob extends BatchedCleanupJob {

        /**
         * Creates the job.
         *
         * @param settings its settings
         */
        TestCleanupJob(CleanupSettings settings) {
            super(settings);
        }

        @Override
        public String name() {
            return JOB_NAME;
        }

        @Override
        public void run() {
            purge(FIRST_TASK, batchStep);
        }
    }
}
