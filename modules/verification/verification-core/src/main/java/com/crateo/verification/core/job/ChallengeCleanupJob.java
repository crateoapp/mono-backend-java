package com.crateo.verification.core.job;

import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_CLEANUP_JOB_NAME;

import com.crateo.platform.core.job.ScheduledCronJob;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.core.config.VerificationProperties;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Nightly deletion of verification challenges that expired more than {@code crateo.verification.cleanup.retention}
 * ago. A used or replaced challenge is deleted on the same schedule, once its expiry has passed. Every instance
 * schedules it; the platform's Redis lock lets only one run it. It deletes in short batches, oldest first along the
 * {@code expires_at} index, each its own transaction, and stops after {@code max-batches-per-run}; whatever is left is
 * deleted the next night.
 */
@Component
public class ChallengeCleanupJob extends ScheduledCronJob {

    private static final Logger log = LoggerFactory.getLogger(ChallengeCleanupJob.class);

    private final Clock clock;
    private final VerificationProperties.Cleanup settings;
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
        super(properties.cleanup().cron(), ZoneId.of(properties.cleanup().zone()),
                properties.cleanup().lock().ttl(), properties.cleanup().lock().attempts(),
                properties.cleanup().lock().retryDelay(), properties.cleanup().lock().retryMultiplier());
        this.clock = clock;
        this.settings = properties.cleanup();
        this.verificationChallengeRepo = verificationChallengeRepo;
    }

    @NonNull
    @Override
    public String name() {
        return VERIFICATION_CLEANUP_JOB_NAME;
    }

    /**
     * Runs as system, since {@code verification_challenge} is a system table: deletes up to {@code batch-size} rows
     * that expired before the run's cut-off, until a batch deletes fewer or {@code max-batches-per-run} is reached. A
     * database failure is logged and ends the run; the next run carries on.
     */
    @Override
    public void run() {
        Instant cutoff = clock.instant().minus(settings.retention());
        TenantContext.runAsSystem(() -> {
            int total = 0;
            try {
                for (int batches = 0; batches < settings.maxBatchesPerRun(); batches++) {
                    int deleted = verificationChallengeRepo.deleteExpired(cutoff, settings.batchSize());
                    total += deleted;
                    if (deleted < settings.batchSize()) {
                        break;
                    }
                }
                log.info("Verification cleanup deleted {} challenges that expired before {}", total, cutoff);
            } catch (DataAccessException e) {
                log.error("Verification cleanup failed after {} challenges; the next run retries it", total, e);
            }
        });
    }
}
