package com.crateo.platform.core.retention;

import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_KEY_FORMAT;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_CRON;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.platform.core.retention.RetentionConstants.RETENTION_JOB_NAME;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_ATTEMPTS;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_DELAY;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_TTL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataAccessResourceFailureException;

/**
 * Tests {@code RetentionJob}: its schedule and lock come from {@code crateo.retention}, it runs every module's
 * cleaner in order, and one module's database failure doesn't stop the others.
 */
class RetentionJobTest {

    private static final String ALPHA = "alpha";
    private static final String BETA = "beta";
    private static final String DATABASE_DOWN = "database is down";
    private static final String BUG = "bug";
    private static final String INVALID_ZONE = "Mars/Olympus_Mons";

    private final RetentionCleaner alphaRetentionCleaner = cleaner(ALPHA);
    private final RetentionCleaner betaRetentionCleaner = cleaner(BETA);

    /**
     * Verifies an unknown zone fails when the job is built, so at startup.
     */
    @Test
    void constructorRejectsUnknownZone() {
        List<RetentionCleaner> retentionCleaners = List.of(alphaRetentionCleaner);
        RetentionProperties properties = RetentionTestFixtures.withZone(INVALID_ZONE);

        assertThatThrownBy(() -> new RetentionJob(retentionCleaners, properties))
                .isInstanceOf(DateTimeException.class);
    }

    /**
     * Verifies the job's name, schedule, lock key and lock settings.
     */
    @Test
    void exposesScheduleAndLock() {
        RetentionJob retentionJob = new RetentionJob(List.of(alphaRetentionCleaner), RetentionTestFixtures.defaults());

        assertThat(retentionJob.name()).isEqualTo(RETENTION_JOB_NAME);
        assertThat(retentionJob.cron()).isEqualTo(DEFAULT_RETENTION_CRON);
        assertThat(retentionJob.zone()).isEqualTo(ZoneId.of(DEFAULT_RETENTION_ZONE));
        assertThat(retentionJob.lockKey()).isEqualTo(String.format(JOB_LOCK_KEY_FORMAT, RETENTION_JOB_NAME));
        assertThat(retentionJob.lockTtl()).isEqualTo(LOCK_TTL);
        assertThat(retentionJob.lockAttempts()).isEqualTo(LOCK_ATTEMPTS);
        assertThat(retentionJob.lockRetryDelay()).isEqualTo(LOCK_RETRY_DELAY);
        assertThat(retentionJob.lockRetryMultiplier()).isEqualTo(LOCK_RETRY_MULTIPLIER);
    }

    /**
     * Verifies every cleaner runs, in the given order.
     */
    @Test
    void runsEveryCleanerInOrder() {
        List<RetentionCleaner> retentionCleaners = List.of(alphaRetentionCleaner, betaRetentionCleaner);
        new RetentionJob(retentionCleaners, RetentionTestFixtures.defaults()).run();

        InOrder order = inOrder(alphaRetentionCleaner, betaRetentionCleaner);
        order.verify(alphaRetentionCleaner).purge();
        order.verify(betaRetentionCleaner).purge();
    }

    /**
     * Verifies a module's database failure is logged and the next module is still cleaned.
     */
    @Test
    void databaseFailureDoesNotStopOtherModules() {
        doThrow(new DataAccessResourceFailureException(DATABASE_DOWN)).when(alphaRetentionCleaner).purge();

        List<RetentionCleaner> retentionCleaners = List.of(alphaRetentionCleaner, betaRetentionCleaner);
        new RetentionJob(retentionCleaners, RetentionTestFixtures.defaults()).run();

        verify(betaRetentionCleaner).purge();
    }

    /**
     * Verifies any other failure is a bug: it stops the run and reaches {@code LockedJobRun}, which logs it.
     */
    @Test
    void otherFailuresStopTheRun() {
        doThrow(new IllegalStateException(BUG)).when(alphaRetentionCleaner).purge();
        List<RetentionCleaner> retentionCleaners = List.of(alphaRetentionCleaner, betaRetentionCleaner);
        RetentionJob retentionJob = new RetentionJob(retentionCleaners, RetentionTestFixtures.defaults());

        assertThatThrownBy(retentionJob::run).isInstanceOf(IllegalStateException.class);
        verify(betaRetentionCleaner, never()).purge();
    }

    /**
     * Verifies the job keeps its own copy of the cleaners, so a later change to the caller's list has no effect.
     */
    @Test
    void keepsOwnCopyOfCleaners() {
        List<RetentionCleaner> retentionCleaners = new ArrayList<>(List.of(alphaRetentionCleaner));
        RetentionJob retentionJob = new RetentionJob(retentionCleaners, RetentionTestFixtures.defaults());
        retentionCleaners.add(betaRetentionCleaner);

        retentionJob.run();

        verify(alphaRetentionCleaner).purge();
        verify(betaRetentionCleaner, never()).purge();
    }

    /**
     * Returns a mocked cleaner of {@code module}.
     *
     * @param module the module
     * @return the cleaner
     */
    private static RetentionCleaner cleaner(String module) {
        RetentionCleaner retentionCleaner = mock(RetentionCleaner.class);
        when(retentionCleaner.module()).thenReturn(module);
        return retentionCleaner;
    }
}
