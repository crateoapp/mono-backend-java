package com.crateo.auth.core.job;

import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.CleanupConstants.AUTH_CLEANUP_JOB_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.repo.SecurityAuditEventRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.platform.core.retention.RetentionProperties;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

/**
 * Unit tests for {@code AuthCleanupJob}: its schedule and lock settings, and its three tasks, each run on its own with
 * one clock reading for the run, as system. The batch loop itself is {@code BatchedCleanupJob}'s, tested there.
 */
class AuthCleanupJobTest {

    private static final String CRON = "0 30 2 * * *";
    private static final String ZONE = "Africa/Lagos";
    private static final Duration IP_RETENTION = Duration.ofDays(90);
    private static final Duration SIGN_UP_RETENTION = Duration.ofDays(30);
    private static final Instant SIGN_UP_CUTOFF = NOW.minus(SIGN_UP_RETENTION);
    private static final String COMPLETED = SignUpStatus.COMPLETED.name();
    private static final int BATCH_SIZE = 100;
    private static final int PARTIAL_BATCH = 40;
    private static final int MAX_BATCHES = 3;
    private static final Duration LOCK_TTL = Duration.ofMinutes(30);
    private static final int LOCK_ATTEMPTS = 3;
    private static final Duration LOCK_RETRY_DELAY = Duration.ofSeconds(2);
    private static final double LOCK_RETRY_MULTIPLIER = 2.0;
    private static final String DATABASE_DOWN = "database down";

    private final RefreshTokenRepo refreshTokenRepo = mock(RefreshTokenRepo.class);
    private final SecurityAuditEventRepo securityAuditEventRepo = mock(SecurityAuditEventRepo.class);
    private final SignUpRepo signUpRepo = mock(SignUpRepo.class);
    private final AuthCleanupJob authCleanupJob = new AuthCleanupJob(CLOCK, signUpRepo, properties(),
            refreshTokenRepo, securityAuditEventRepo);

    /**
     * Verifies the job's name, schedule and lock settings come from {@code crateo.auth.cleanup}.
     */
    @Test
    void exposesScheduleAndLockSettings() {
        assertThat(authCleanupJob.name()).isEqualTo(AUTH_CLEANUP_JOB_NAME);
        assertThat(authCleanupJob.cron()).isEqualTo(CRON);
        assertThat(authCleanupJob.zone()).isEqualTo(ZoneId.of(ZONE));
        assertThat(authCleanupJob.lockTtl()).isEqualTo(LOCK_TTL);
        assertThat(authCleanupJob.lockAttempts()).isEqualTo(LOCK_ATTEMPTS);
        assertThat(authCleanupJob.lockRetryDelay()).isEqualTo(LOCK_RETRY_DELAY);
        assertThat(authCleanupJob.lockRetryMultiplier()).isEqualTo(LOCK_RETRY_MULTIPLIER);
    }

    /**
     * Verifies the three tasks run, each batched with {@code batch-size}: the token and IP tasks with the clock's time
     * as the cut-off, the sign-up task with {@code COMPLETED} and the clock's time less {@code sign-up-retention}.
     */
    @Test
    void runsAllTasksWithTheirCutoffs() {
        when(refreshTokenRepo.deleteExpired(NOW, BATCH_SIZE)).thenReturn(BATCH_SIZE, PARTIAL_BATCH);
        when(securityAuditEventRepo.clearExpiredClientIps(NOW, BATCH_SIZE)).thenReturn(PARTIAL_BATCH);
        when(signUpRepo.deleteCompletedBefore(BATCH_SIZE, SIGN_UP_CUTOFF, COMPLETED))
                .thenReturn(BATCH_SIZE, PARTIAL_BATCH);

        authCleanupJob.run();

        verify(refreshTokenRepo, times(2)).deleteExpired(NOW, BATCH_SIZE);
        verify(securityAuditEventRepo, times(1)).clearExpiredClientIps(NOW, BATCH_SIZE);
        verify(signUpRepo, times(2)).deleteCompletedBefore(BATCH_SIZE, SIGN_UP_CUTOFF, COMPLETED);
    }

    /**
     * Verifies a database failure in one task is logged and the tasks after it still run.
     */
    @Test
    void failureInOneTaskDoesNotStopTheOthers() {
        when(refreshTokenRepo.deleteExpired(eq(NOW), anyInt())).thenThrow(new QueryTimeoutException(DATABASE_DOWN));
        when(securityAuditEventRepo.clearExpiredClientIps(eq(NOW), anyInt()))
                .thenThrow(new QueryTimeoutException(DATABASE_DOWN));

        authCleanupJob.run();

        verify(signUpRepo).deleteCompletedBefore(BATCH_SIZE, SIGN_UP_CUTOFF, COMPLETED);
    }

    /**
     * Verifies every task runs in a system scope, since they cross every business, and the scope ends with the run.
     */
    @Test
    void runsAsSystem() {
        List<Boolean> scopes = new ArrayList<>();
        when(refreshTokenRepo.deleteExpired(NOW, BATCH_SIZE)).thenAnswer(call -> {
            scopes.add(TenantContext.isSystem());
            return 0;
        });
        when(securityAuditEventRepo.clearExpiredClientIps(NOW, BATCH_SIZE)).thenAnswer(call -> {
            scopes.add(TenantContext.isSystem());
            return 0;
        });
        when(signUpRepo.deleteCompletedBefore(BATCH_SIZE, SIGN_UP_CUTOFF, COMPLETED)).thenAnswer(call -> {
            scopes.add(TenantContext.isSystem());
            return 0;
        });

        authCleanupJob.run();

        assertThat(scopes).containsExactly(true, true, true);
        assertThat(TenantContext.isSystem()).isFalse();
    }

    /**
     * Returns auth settings carrying only the cleanup group.
     *
     * @return the settings
     */
    private static AuthProperties properties() {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.cleanup()).thenReturn(new AuthProperties.Cleanup(CRON, ZONE, IP_RETENTION, SIGN_UP_RETENTION,
                BATCH_SIZE, MAX_BATCHES, new RetentionProperties.Lock(LOCK_TTL, LOCK_ATTEMPTS, LOCK_RETRY_DELAY,
                LOCK_RETRY_MULTIPLIER)));
        return properties;
    }
}
