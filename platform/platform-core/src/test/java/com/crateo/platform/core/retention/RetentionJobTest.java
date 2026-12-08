package com.crateo.platform.core.retention;

import static com.crateo.platform.core.job.JobConstants.JOB_LOCK_KEY_FORMAT;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_CRON;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.platform.core.retention.RetentionConstants.RETENTION_JOB_NAME;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_ATTEMPTS;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_DELAY;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_RETRY_MULTIPLIER;
import static com.crateo.platform.core.retention.RetentionTestFixtures.LOCK_TTL;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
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

    private final RetentionCleaner alpha = cleaner(ALPHA);
    private final RetentionCleaner beta = cleaner(BETA);

    /**
     * Verifies the constructor rejects {@code null} cleaners or settings.
     */
    @Test
    void constructorRejectsNullArguments() {
        List<RetentionCleaner> cleaners = List.of(alpha);
        RetentionProperties properties = RetentionTestFixtures.defaults();

        expectValidationFailure(() -> new RetentionJob(null, properties));
        expectValidationFailure(() -> new RetentionJob(cleaners, null));
    }

    /**
     * Verifies an unknown zone fails when the job is built, so at startup.
     */
    @Test
    void constructorRejectsUnknownZone() {
        List<RetentionCleaner> cleaners = List.of(alpha);
        RetentionProperties properties = RetentionTestFixtures.withZone(INVALID_ZONE);

        assertThatThrownBy(() -> new RetentionJob(cleaners, properties)).isInstanceOf(DateTimeException.class);
    }

    /**
     * Verifies the job's name, schedule, lock key and lock settings.
     */
    @Test
    void exposesScheduleAndLock() {
        RetentionJob job = new RetentionJob(List.of(alpha), RetentionTestFixtures.defaults());

        assertThat(job.name()).isEqualTo(RETENTION_JOB_NAME);
        assertThat(job.cron()).isEqualTo(DEFAULT_RETENTION_CRON);
        assertThat(job.zone()).isEqualTo(ZoneId.of(DEFAULT_RETENTION_ZONE));
        assertThat(job.lockKey()).isEqualTo(String.format(JOB_LOCK_KEY_FORMAT, RETENTION_JOB_NAME));
        assertThat(job.lockTtl()).isEqualTo(LOCK_TTL);
        assertThat(job.lockAttempts()).isEqualTo(LOCK_ATTEMPTS);
        assertThat(job.lockRetryDelay()).isEqualTo(LOCK_RETRY_DELAY);
        assertThat(job.lockRetryMultiplier()).isEqualTo(LOCK_RETRY_MULTIPLIER);
    }

    /**
     * Verifies every cleaner runs, in the given order.
     */
    @Test
    void runsEveryCleanerInOrder() {
        new RetentionJob(List.of(alpha, beta), RetentionTestFixtures.defaults()).run();

        InOrder order = inOrder(alpha, beta);
        order.verify(alpha).purge();
        order.verify(beta).purge();
    }

    /**
     * Verifies a module's database failure is logged and the next module is still cleaned.
     */
    @Test
    void databaseFailureDoesNotStopOtherModules() {
        doThrow(new DataAccessResourceFailureException(DATABASE_DOWN)).when(alpha).purge();

        new RetentionJob(List.of(alpha, beta), RetentionTestFixtures.defaults()).run();

        verify(beta).purge();
    }

    /**
     * Verifies any other failure is a bug: it stops the run and reaches {@code LockedJobRun}, which logs it.
     */
    @Test
    void otherFailuresStopTheRun() {
        doThrow(new IllegalStateException(BUG)).when(alpha).purge();
        RetentionJob job = new RetentionJob(List.of(alpha, beta), RetentionTestFixtures.defaults());

        assertThatThrownBy(job::run).isInstanceOf(IllegalStateException.class);
        verify(beta, never()).purge();
    }

    /**
     * Verifies the job keeps its own copy of the cleaners, so a later change to the caller's list has no effect.
     */
    @Test
    void keepsOwnCopyOfCleaners() {
        List<RetentionCleaner> cleaners = new ArrayList<>(List.of(alpha));
        RetentionJob job = new RetentionJob(cleaners, RetentionTestFixtures.defaults());
        cleaners.add(beta);

        job.run();

        verify(alpha).purge();
        verify(beta, never()).purge();
    }

    /**
     * Returns a mocked cleaner of {@code module}.
     *
     * @param module the module
     * @return the cleaner
     */
    private static RetentionCleaner cleaner(String module) {
        RetentionCleaner cleaner = mock(RetentionCleaner.class);
        when(cleaner.module()).thenReturn(module);
        return cleaner;
    }
}
