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

/**
 * Unit tests for {@code ChallengeCleanupJob}: its name and schedule, its cut-off (one retention before now) and its
 * system scope. The batch loop itself is {@code BatchedCleanupJob}'s, tested there.
 */
class ChallengeCleanupJobTest {

    private static final int BATCH_SIZE = 100;
    private static final int SHORT_BATCH = 40;
    private static final int MAX_BATCHES = 3;
    private static final Map<String, String> SMALL_BATCHES = Map.of(
            "cleanup.batch-size", String.valueOf(BATCH_SIZE),
            "cleanup.max-batches-per-run", String.valueOf(MAX_BATCHES));
    private static final Instant CUTOFF = NOW.minus(RETENTION);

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
     * Verifies every batch deletes with {@code batch-size} and the run's cut-off, one retention before now, until a
     * batch comes back short.
     */
    @Test
    void deletesBeforeTheRetentionCutoff() {
        when(verificationChallengeRepo.deleteExpired(CUTOFF, BATCH_SIZE)).thenReturn(BATCH_SIZE, SHORT_BATCH);

        challengeCleanupJob.run();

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
