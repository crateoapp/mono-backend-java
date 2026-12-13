package com.crateo.auth.core.job;

import static com.crateo.auth.core.constant.signup.SignUpConstants.OPEN_STATUSES;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_RECOVERY_JOB_NAME;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.signup.SignUpSagaService;
import com.crateo.platform.core.job.ScheduledCronJob;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/**
 * Finishes sign-ups the after-commit run didn't (design doc §7, "a recovery job finishes half-completed sign-ups
 * using the same keys"): retries after a failed step, sagas the executor rejected, and runs lost when an instance
 * stopped. Every minute by default; one instance at a time, under the platform's job lock. Reads due IDs oldest first
 * along {@code ix_sign_up_status_next_attempt}, so a run costs O(batch) and never scans the table.
 */
@Component
public class SignUpRecoveryJob extends ScheduledCronJob {

    private static final Logger log = LoggerFactory.getLogger(SignUpRecoveryJob.class);

    private final Clock clock;
    private final SignUpRepo signUpRepo;
    private final SignUpSagaService signUpSagaService;
    private final AuthProperties.Recovery settings;

    /**
     * Creates the job.
     *
     * @param clock             the clock that decides what is due
     * @param properties        the auth settings, for the schedule, batch sizes and lock
     * @param signUpRepo        finds due sign-ups
     * @param signUpSagaService runs them
     * @throws java.time.DateTimeException when {@code crateo.auth.sign-up-saga.recovery.zone} is not a valid time zone
     */
    public SignUpRecoveryJob(
            Clock clock,
            AuthProperties properties,
            SignUpRepo signUpRepo,
            SignUpSagaService signUpSagaService
    ) {
        super(properties.signUpSaga().recovery().cron(), ZoneId.of(properties.signUpSaga().recovery().zone()),
                properties.signUpSaga().recovery().lock().ttl(), properties.signUpSaga().recovery().lock().attempts(),
                properties.signUpSaga().recovery().lock().retryDelay(),
                properties.signUpSaga().recovery().lock().retryMultiplier());
        this.clock = clock;
        this.signUpRepo = signUpRepo;
        this.signUpSagaService = signUpSagaService;
        this.settings = properties.signUpSaga().recovery();
    }

    @Override
    public String name() {
        return SIGN_UP_RECOVERY_JOB_NAME;
    }

    /**
     * Reads up to {@code batch-size} due IDs, in the system scope since {@code sign_up} has no tenant, and resumes
     * each with no scope held, until a batch comes back short or {@code max-batches-per-run} is reached.
     */
    @Override
    public void run() {
        int total = 0;
        for (int batches = 0; batches < settings.maxBatchesPerRun(); batches++) {
            List<UUID> due = TenantContext.callAsSystem(() ->
                    signUpRepo.findDueIds(OPEN_STATUSES, clock.instant(), Limit.of(settings.batchSize())));
            due.forEach(this::resume);
            total += due.size();
            if (due.size() < settings.batchSize()) {
                break;
            }
        }
        log.debug("Sign-up recovery handled {} due sign-ups", total);
    }

    /**
     * Resumes one due sign-up. A database failure is logged and skips only this sign-up, which stays due for a later
     * run.
     *
     * @param signUpId the due sign-up
     */
    private void resume(UUID signUpId) {
        try {
            signUpSagaService.resume(signUpId);
        } catch (DataAccessException e) {
            log.error("Sign-up recovery of {} failed; a later run retries it", signUpId, e);
        }
    }
}
