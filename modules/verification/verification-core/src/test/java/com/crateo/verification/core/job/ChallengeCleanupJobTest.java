package com.crateo.verification.core.job;

import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.verification.core.VerificationTestFixtures.CLOCK;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.PROPERTIES;
import static com.crateo.verification.core.VerificationTestFixtures.RETENTION;
import static com.crateo.verification.core.VerificationTestFixtures.properties;
import static com.crateo.verification.core.constant.ChallengeConstants.DEFAULT_VERIFICATION_CLEANUP_CRON;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_CLEANUP_JOB_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

/**
 * Unit tests for {@code ChallengeCleanupJob}: its name and schedule, and the batch loop, which deletes challenges that
 * expired more than the retention ago, stops at a short batch or at {@code max-batches-per-run}, runs as system, and
 * survives a database failure.
 */
class ChallengeCleanupJobTest {

    private static final int BATCH_SIZE = 100;
    private static final int SHORT_BATCH = 40;
    private static final int MAX_BATCHES = 3;
    private static final Map<String, String> SMALL_BATCHES = Map.of(
            "cleanup.batch-size", String.valueOf(BATCH_SIZE),
            "cleanup.max-batches-per-run", String.valueOf(MAX_BATCHES));
    private static final Instant CUTOFF = NOW.minus(RETENTION);
    private static final String DATABASE_DOWN = "database down";

    private final VerificationChallengeRepo verificationChallengeRepo = mock(VerificationChallengeRepo.class);
    private final ChallengeCleanupJob challengeCleanupJob =
            new ChallengeCleanupJob(CLOCK, properties(SMALL_BATCHES), verificationChallengeRepo);

    /**
     * Verifies the job is named {@code VERIFICATION_CLEANUP}, its lock key's suffix, and runs on the default
     * schedule.
     */
    @Test
    void nameAndSchedule() {
        ChallengeCleanupJob defaultChallengeCleanupJob =
                new ChallengeCleanupJob(CLOCK, PROPERTIES, verificationChallengeRepo);

        assertThat(defaultChallengeCleanupJob.name()).isEqualTo(VERIFICATION_CLEANUP_JOB_NAME);
        assertThat(defaultChallengeCleanupJob.cron()).isEqualTo(DEFAULT_VERIFICATION_CLEANUP_CRON);
        assertThat(defaultChallengeCleanupJob.zone()).isEqualTo(ZoneId.of(DEFAULT_RETENTION_ZONE));
    }

    /**
     * Verifies a full batch is followed by another, a short batch ends the run, and every batch uses the cut-off of
     * the run: now minus the retention.
     */
    @Test
    void stopsAfterAShortBatch() {
        when(verificationChallengeRepo.deleteExpired(CUTOFF, BATCH_SIZE)).thenReturn(BATCH_SIZE, SHORT_BATCH);

        challengeCleanupJob.run();

        verify(verificationChallengeRepo, times(2)).deleteExpired(CUTOFF, BATCH_SIZE);
    }

    /**
     * Verifies a run deletes at most {@code max-batches-per-run} batches, even when every batch is full; the rest
     * waits for the next run.
     */
    @Test
    void stopsAtMaxBatches() {
        when(verificationChallengeRepo.deleteExpired(CUTOFF, BATCH_SIZE)).thenReturn(BATCH_SIZE);

        challengeCleanupJob.run();

        verify(verificationChallengeRepo, times(MAX_BATCHES)).deleteExpired(CUTOFF, BATCH_SIZE);
    }

    /**
     * Verifies a database failure is logged and ends the run without reaching the scheduler.
     */
    @Test
    void databaseFailureEndsTheRun() {
        when(verificationChallengeRepo.deleteExpired(eq(CUTOFF), anyInt()))
                .thenReturn(BATCH_SIZE)
                .thenThrow(new QueryTimeoutException(DATABASE_DOWN));

        assertThatCode(challengeCleanupJob::run).doesNotThrowAnyException();
        verify(verificationChallengeRepo, times(2)).deleteExpired(CUTOFF, BATCH_SIZE);
    }

    /**
     * Verifies the deletes run in the system scope, since {@code verification_challenge} is a system table, and the
     * scope ends with the run.
     */
    @Test
    void runsAsSystem() {
        List<Boolean> scopes = new ArrayList<>();
        when(verificationChallengeRepo.deleteExpired(CUTOFF, BATCH_SIZE)).thenAnswer(invocation -> {
            scopes.add(TenantContext.isSystem());
            return SHORT_BATCH;
        });

        challengeCleanupJob.run();

        assertThat(scopes).containsExactly(true);
        assertThat(TenantContext.isSystem()).isFalse();
    }
}
