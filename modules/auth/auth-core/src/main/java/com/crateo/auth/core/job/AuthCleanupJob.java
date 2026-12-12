package com.crateo.auth.core.job;

import static com.crateo.auth.core.constant.CleanupConstants.AUTH_CLEANUP_JOB_NAME;
import static com.crateo.auth.core.constant.CleanupConstants.TASK_AUDIT_CLIENT_IPS;
import static com.crateo.auth.core.constant.CleanupConstants.TASK_COMPLETED_SIGN_UPS;
import static com.crateo.auth.core.constant.CleanupConstants.TASK_EXPIRED_REFRESH_TOKENS;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.platform.core.retention.BatchedCleanupJob;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Nightly cleanup of AuthModule's own tables: deletes expired refresh tokens, clears client IPs from audit events
 * once they are past {@code crateo.auth.cleanup.audit-ip-retention}, and deletes {@code COMPLETED} sign-ups older than
 * {@code crateo.auth.cleanup.sign-up-retention}, keeping {@code FAILED} and open ones. Every instance schedules it; the
 * platform's Redis lock lets only one run it. Each task works in short batches, oldest rows first along an index, and
 * stops after {@code max-batches-per-run}; whatever is left is done the next night. A database failure in one task is
 * logged and does not stop the others.
 */
@Component
public class AuthCleanupJob extends BatchedCleanupJob {

    private final RefreshTokenRepo refreshTokenRepo;
    private final SecurityAuditEventRepo securityAuditEventRepo;
    private final SignUpRepo signUpRepo;
    private final Clock clock;
    private final Duration signUpRetention;

    /**
     * Creates the job.
     *
     * @param refreshTokenRepo       the refresh-token rows
     * @param securityAuditEventRepo the audit rows
     * @param signUpRepo             the sign-up rows
     * @param clock                  the clock that decides what has expired
     * @param properties             the auth settings, for the schedule, batch sizes, lock and sign-up retention
     * @throws java.time.DateTimeException when {@code crateo.auth.cleanup.zone} is not a valid time zone
     */
    public AuthCleanupJob(
            Clock clock,
            SignUpRepo signUpRepo,
            AuthProperties properties,
            RefreshTokenRepo refreshTokenRepo,
            SecurityAuditEventRepo securityAuditEventRepo
    ) {
        super(properties.cleanup());
        this.refreshTokenRepo = refreshTokenRepo;
        this.securityAuditEventRepo = securityAuditEventRepo;
        this.signUpRepo = signUpRepo;
        this.clock = clock;
        this.signUpRetention = properties.cleanup().signUpRetention();
    }

    @Override
    public String name() {
        return AUTH_CLEANUP_JOB_NAME;
    }

    /**
     * Runs the three tasks as system, since the tables are read across every business, with one cut-off time for the
     * run; completed sign-ups are kept {@code signUpRetention} before it.
     */
    @Override
    public void run() {
        Instant now = clock.instant();
        Instant signUpCutoff = now.minus(signUpRetention);
        String completed = SignUpStatus.COMPLETED.name();
        TenantContext.runAsSystem(() -> {
            purge(TASK_EXPIRED_REFRESH_TOKENS, limit -> refreshTokenRepo.deleteExpired(now, limit));
            purge(TASK_AUDIT_CLIENT_IPS, limit -> securityAuditEventRepo.clearExpiredClientIps(now, limit));
            purge(TASK_COMPLETED_SIGN_UPS, limit -> signUpRepo.deleteCompletedBefore(limit, signUpCutoff, completed));
        });
    }
}
