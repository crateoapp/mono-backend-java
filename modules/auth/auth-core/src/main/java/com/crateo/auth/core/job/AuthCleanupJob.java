package com.crateo.auth.core.job;

import static com.crateo.auth.core.constant.CleanupConstants.AUTH_CLEANUP_JOB_NAME;
import static com.crateo.auth.core.constant.CleanupConstants.TASK_AUDIT_CLIENT_IPS;
import static com.crateo.auth.core.constant.CleanupConstants.TASK_EXPIRED_REFRESH_TOKENS;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.platform.core.job.CronJob;
import com.crateo.platform.core.retention.RetentionProperties;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.function.IntUnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Nightly cleanup of AuthModule's own tables: deletes expired refresh tokens and clears client IPs from audit events
 * once they are past {@code crateo.auth.cleanup.audit-ip-retention}. Every instance schedules it; the platform's Redis
 * lock lets only one run it. Each task works in short batches, oldest rows first along an index, and stops after
 * {@code max-batches-per-run}; whatever is left is done the next night. A database failure in one task is logged and
 * does not stop the other.
 */
@Component
public class AuthCleanupJob implements CronJob {

    private static final Logger log = LoggerFactory.getLogger(AuthCleanupJob.class);

    private final RefreshTokenRepo refreshTokens;
    private final SecurityAuditEventRepo auditEvents;
    private final Clock clock;
    private final AuthProperties.Cleanup settings;
    private final RetentionProperties.Lock lock;
    private final ZoneId zone;

    /**
     * Creates the job.
     *
     * @param refreshTokens the refresh-token rows
     * @param auditEvents   the audit rows
     * @param clock         the clock that decides what has expired
     * @param properties    the auth settings, for the schedule, batch sizes and lock
     * @throws java.time.DateTimeException when {@code crateo.auth.cleanup.zone} is not a valid time zone
     */
    public AuthCleanupJob(@NotNull RefreshTokenRepo refreshTokens,
                          @NotNull SecurityAuditEventRepo auditEvents, @NotNull Clock clock,
                          @NotNull AuthProperties properties) {
        this.refreshTokens = refreshTokens;
        this.auditEvents = auditEvents;
        this.clock = clock;
        this.settings = properties.cleanup();
        this.lock = settings.lock();
        this.zone = ZoneId.of(settings.zone());
    }

    @Override
    public String name() {
        return AUTH_CLEANUP_JOB_NAME;
    }

    @Override
    public String cron() {
        return settings.cron();
    }

    @Override
    public ZoneId zone() {
        return zone;
    }

    @Override
    public Duration lockTtl() {
        return lock.ttl();
    }

    @Override
    public int lockAttempts() {
        return lock.attempts();
    }

    @Override
    public Duration lockRetryDelay() {
        return lock.retryDelay();
    }

    @Override
    public double lockRetryMultiplier() {
        return lock.retryMultiplier();
    }

    /**
     * Runs both tasks as system, since the tables are read across every business, with one cut-off time for the run.
     */
    @Override
    public void run() {
        Instant now = clock.instant();
        TenantContext.runAsSystem(() -> {
            purge(TASK_EXPIRED_REFRESH_TOKENS, limit -> refreshTokens.deleteExpired(now, limit));
            purge(TASK_AUDIT_CLIENT_IPS, limit -> auditEvents.clearExpiredClientIps(now, limit));
        });
    }

    /**
     * Runs {@code batch} until it changes fewer rows than a full batch, or {@code max-batches-per-run} is reached.
     * Each batch is its own short transaction. A database failure is logged and ends this task only.
     *
     * @param task  the task's name, for the log
     * @param batch changes up to the given number of rows and returns how many it changed
     */
    private void purge(String task, IntUnaryOperator batch) {
        int total = 0;
        try {
            for (int batches = 0; batches < settings.maxBatchesPerRun(); batches++) {
                int changed = batch.applyAsInt(settings.batchSize());
                total += changed;
                if (changed < settings.batchSize()) {
                    break;
                }
            }
            log.info("Auth cleanup of {} changed {} rows", task, total);
        } catch (DataAccessException e) {
            log.error("Auth cleanup of {} failed after {} rows; the next run retries it", task, total, e);
        }
    }
}
