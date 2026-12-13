package com.crateo.auth.core.job;

import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RECOVERY_CRON;
import static com.crateo.auth.core.constant.signup.SignUpConstants.OPEN_STATUSES;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_RECOVERY_JOB_NAME;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.signup.SignUpSagaService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.retention.RetentionProperties;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.domain.Limit;

/**
 * Unit tests for {@code SignUpRecoveryJob}: its schedule and name, the batches it reads (stopping at a short batch or
 * at {@code max-batches-per-run}), the scopes it reads and resumes in, and a database failure on one sign-up skipping
 * only that sign-up.
 */
class SignUpRecoveryJobTest {

    private static final int BATCH_SIZE = 2;
    private static final int MAX_BATCHES = 3;
    private static final Map<String, String> SMALL_BATCHES = Map.of(
            "sign-up-saga.recovery.batch-size", String.valueOf(BATCH_SIZE),
            "sign-up-saga.recovery.max-batches-per-run", String.valueOf(MAX_BATCHES));
    private static final Limit LIMIT = Limit.of(BATCH_SIZE);

    private final SignUpRepo signUpRepo = mock(SignUpRepo.class);
    private final SignUpSagaService signUpSagaService = mock(SignUpSagaService.class);
    private final SignUpRecoveryJob signUpRecoveryJob =
            new SignUpRecoveryJob(CLOCK, boundProperties(SMALL_BATCHES), signUpRepo, signUpSagaService);

    /**
     * Verifies the job is named {@code SIGN_UP_RECOVERY}, its lock key's suffix, and takes its default schedule and its
     * lock settings from {@code crateo.auth.sign-up-saga.recovery}.
     */
    @Test
    void nameScheduleAndLock() {
        AuthProperties properties = boundProperties(Map.of());
        RetentionProperties.Lock lock = properties.signUpSaga().recovery().lock();
        SignUpRecoveryJob defaultSignUpRecoveryJob =
                new SignUpRecoveryJob(CLOCK, properties, signUpRepo, signUpSagaService);

        assertThat(defaultSignUpRecoveryJob.name()).isEqualTo(SIGN_UP_RECOVERY_JOB_NAME);
        assertThat(defaultSignUpRecoveryJob.cron()).isEqualTo(DEFAULT_SIGN_UP_RECOVERY_CRON);
        assertThat(defaultSignUpRecoveryJob.zone()).isEqualTo(ZoneId.of(DEFAULT_RETENTION_ZONE));
        assertThat(defaultSignUpRecoveryJob.lockTtl()).isEqualTo(lock.ttl());
        assertThat(defaultSignUpRecoveryJob.lockAttempts()).isEqualTo(lock.attempts());
        assertThat(defaultSignUpRecoveryJob.lockRetryDelay()).isEqualTo(lock.retryDelay());
        assertThat(defaultSignUpRecoveryJob.lockRetryMultiplier()).isEqualTo(lock.retryMultiplier());
    }

    /**
     * Verifies nothing is resumed when no sign-up is due.
     */
    @Test
    void resumesNothingWhenNoneDue() {
        when(signUpRepo.findDueIds(OPEN_STATUSES, NOW, LIMIT)).thenReturn(List.of());

        signUpRecoveryJob.run();

        verify(signUpRepo).findDueIds(OPEN_STATUSES, NOW, LIMIT);
        verify(signUpSagaService, never()).resume(any());
    }

    /**
     * Verifies a full batch is followed by another, and a short batch ends the run; every due sign-up is resumed, in
     * order.
     */
    @Test
    void stopsAfterAShortBatch() {
        UUID first = Ids.newId();
        UUID second = Ids.newId();
        UUID third = Ids.newId();
        when(signUpRepo.findDueIds(OPEN_STATUSES, NOW, LIMIT)).thenReturn(List.of(first, second), List.of(third));

        signUpRecoveryJob.run();

        verify(signUpRepo, times(2)).findDueIds(OPEN_STATUSES, NOW, LIMIT);
        InOrder order = inOrder(signUpSagaService);
        order.verify(signUpSagaService).resume(first);
        order.verify(signUpSagaService).resume(second);
        order.verify(signUpSagaService).resume(third);
    }

    /**
     * Verifies a run reads at most {@code max-batches-per-run} batches, even when every batch is full; the rest waits
     * for the next run.
     */
    @Test
    void stopsAtMaxBatches() {
        when(signUpRepo.findDueIds(OPEN_STATUSES, NOW, LIMIT))
                .thenAnswer(invocation -> List.of(Ids.newId(), Ids.newId()));

        signUpRecoveryJob.run();

        verify(signUpRepo, times(MAX_BATCHES)).findDueIds(OPEN_STATUSES, NOW, LIMIT);
        verify(signUpSagaService, times(MAX_BATCHES * BATCH_SIZE)).resume(any());
    }

    /**
     * Verifies a database failure resuming one sign-up is logged and the run goes on to the next.
     */
    @Test
    void databaseFailureSkipsOnlyThatSignUp() {
        UUID failing = Ids.newId();
        UUID next = Ids.newId();
        when(signUpRepo.findDueIds(OPEN_STATUSES, NOW, LIMIT)).thenReturn(List.of(failing, next), List.of());
        doThrow(new QueryTimeoutException(failing.toString())).when(signUpSagaService).resume(failing);

        signUpRecoveryJob.run();

        verify(signUpSagaService).resume(next);
    }

    /**
     * Verifies the due IDs are read in the system scope, since {@code sign_up} has no tenant, but each sign-up is
     * resumed with no scope held, since its steps set their own.
     */
    @Test
    void readsAsSystemAndResumesWithNoScope() {
        UUID signUpId = Ids.newId();
        when(signUpRepo.findDueIds(OPEN_STATUSES, NOW, LIMIT)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return List.of(signUpId);
        });
        doAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            assertThat(TenantContext.currentIfPresent()).isEmpty();
            return null;
        }).when(signUpSagaService).resume(signUpId);

        signUpRecoveryJob.run();

        verify(signUpSagaService).resume(signUpId);
        assertThat(TenantContext.isSystem()).isFalse();
    }
}
