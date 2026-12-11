package com.crateo.verification.core.job;

import static com.crateo.verification.core.constant.ChallengeConstants.TASK_EXPIRED_CHALLENGES;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_CLEANUP_JOB_NAME;

import com.crateo.platform.core.retention.BatchedCleanupJob;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.core.config.VerificationProperties;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

/**
 * Nightly deletion of verification challenges that expired more than {@code crateo.verification.cleanup.retention}
 * ago. A used or replaced challenge is deleted on the same schedule, once its expiry has passed. Every instance
 * schedules it; the platform's Redis lock lets only one run it. It deletes in short batches, oldest first along the
 * {@code expires_at} index, each its own transaction, and stops after {@code max-batches-per-run}; whatever is left is
 * deleted the next night.
 */
@Component
public class ChallengeCleanupJob extends BatchedCleanupJob {

    private final Clock clock;
    private final Duration retention;
    private final VerificationChallengeRepo verificationChallengeRepo;

    /**
     * Creates the job.
     *
     * @param clock                     the clock that decides what has expired
     * @param properties                the verification settings, for the schedule, retention, batch sizes and lock
     * @param verificationChallengeRepo the challenge rows
     * @throws java.time.DateTimeException when {@code crateo.verification.cleanup.zone} is not a valid time zone
     */
    public ChallengeCleanupJob(
            Clock clock,
            VerificationProperties properties,
            VerificationChallengeRepo verificationChallengeRepo
    ) {
        super(properties.cleanup());
        this.clock = clock;
        this.retention = properties.cleanup().retention();
        this.verificationChallengeRepo = verificationChallengeRepo;
    }

    @NonNull
    @Override
    public String name() {
        return VERIFICATION_CLEANUP_JOB_NAME;
    }

    /**
     * Runs as system, since {@code verification_challenge} is a system table: deletes the challenges that expired
     * before the run's cut-off, one retention before now.
     */
    @Override
    public void run() {
        Instant cutoff = clock.instant().minus(retention);
        TenantContext.runAsSystem(() -> purge(TASK_EXPIRED_CHALLENGES,
                limit -> verificationChallengeRepo.deleteExpired(cutoff, limit)));
    }
}
