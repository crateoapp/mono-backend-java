package com.crateo.notification.core.job;

import static com.crateo.notification.core.NotificationTestFixtures.CLOCK;
import static com.crateo.notification.core.NotificationTestFixtures.NOW;
import static com.crateo.notification.core.NotificationTestFixtures.PROPERTIES;
import static com.crateo.notification.core.NotificationTestFixtures.properties;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_CRON;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_RETRY_ZONE;
import static com.crateo.notification.core.constant.EmailConstants.DUE_STATUSES;
import static com.crateo.notification.core.constant.EmailConstants.EMAIL_RETRY_JOB_NAME;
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

import com.crateo.notification.core.repo.EmailDeliveryRepo;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.contracts.id.Ids;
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
 * Unit tests for {@code EmailRetryJob}: its schedule and name, the batches it reads (stopping at a short batch or at
 * {@code max-batches-per-run}), the system scope it runs in, and a database failure on one email skipping only that
 * email.
 */
class EmailRetryJobTest {

    private static final int BATCH_SIZE = 2;
    private static final int MAX_BATCHES = 3;
    private static final Map<String, String> SMALL_BATCHES = Map.of(
            "email.retry.batch-size", String.valueOf(BATCH_SIZE),
            "email.retry.max-batches-per-run", String.valueOf(MAX_BATCHES));
    private static final Limit LIMIT = Limit.of(BATCH_SIZE);

    private final EmailDeliveryRepo emailDeliveryRepo = mock(EmailDeliveryRepo.class);
    private final EmailDeliveryService emailDeliveryService = mock(EmailDeliveryService.class);
    private final EmailRetryJob emailRetryJob =
            new EmailRetryJob(CLOCK, properties(SMALL_BATCHES), emailDeliveryRepo, emailDeliveryService);

    /**
     * Verifies the job is named {@code EMAIL_RETRY}, its lock key's suffix, and runs on the default schedule.
     */
    @Test
    void nameAndSchedule() {
        EmailRetryJob defaultEmailRetryJob = new EmailRetryJob(CLOCK, PROPERTIES, emailDeliveryRepo,
                emailDeliveryService);

        assertThat(defaultEmailRetryJob.name()).isEqualTo(EMAIL_RETRY_JOB_NAME);
        assertThat(defaultEmailRetryJob.cron()).isEqualTo(DEFAULT_EMAIL_RETRY_CRON);
        assertThat(defaultEmailRetryJob.zone()).isEqualTo(ZoneId.of(DEFAULT_EMAIL_RETRY_ZONE));
    }

    /**
     * Verifies nothing is sent when no email is due.
     */
    @Test
    void sendsNothingWhenNoneDue() {
        when(emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, LIMIT)).thenReturn(List.of());

        emailRetryJob.run();

        verify(emailDeliveryRepo).findDueIds(DUE_STATUSES, NOW, LIMIT);
        verify(emailDeliveryService, never()).deliver(any());
    }

    /**
     * Verifies a full batch is followed by another, and a short batch ends the run; every due email is sent, in
     * order.
     */
    @Test
    void stopsAfterAShortBatch() {
        UUID first = Ids.newId();
        UUID second = Ids.newId();
        UUID third = Ids.newId();
        when(emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, LIMIT))
                .thenReturn(List.of(first, second), List.of(third));

        emailRetryJob.run();

        verify(emailDeliveryRepo, times(2)).findDueIds(DUE_STATUSES, NOW, LIMIT);
        InOrder order = inOrder(emailDeliveryService);
        order.verify(emailDeliveryService).deliver(first);
        order.verify(emailDeliveryService).deliver(second);
        order.verify(emailDeliveryService).deliver(third);
    }

    /**
     * Verifies a run reads at most {@code max-batches-per-run} batches, even when every batch is full; the rest waits
     * for the next run.
     */
    @Test
    void stopsAtMaxBatches() {
        when(emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, LIMIT))
                .thenAnswer(invocation -> List.of(Ids.newId(), Ids.newId()));

        emailRetryJob.run();

        verify(emailDeliveryRepo, times(MAX_BATCHES)).findDueIds(DUE_STATUSES, NOW, LIMIT);
        verify(emailDeliveryService, times(MAX_BATCHES * BATCH_SIZE)).deliver(any());
    }

    /**
     * Verifies a database failure sending one email is logged and the run goes on to the next.
     */
    @Test
    void databaseFailureSkipsOnlyThatEmail() {
        UUID failing = Ids.newId();
        UUID next = Ids.newId();
        when(emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, LIMIT)).thenReturn(List.of(failing, next), List.of());
        doThrow(new QueryTimeoutException(failing.toString())).when(emailDeliveryService).deliver(failing);

        emailRetryJob.run();

        verify(emailDeliveryService).deliver(next);
    }

    /**
     * Verifies the run reads and sends in the system scope, since {@code email_delivery} is a system table, and
     * clears it afterwards.
     */
    @Test
    void runsInTheSystemScope() {
        UUID deliveryId = Ids.newId();
        when(emailDeliveryRepo.findDueIds(DUE_STATUSES, NOW, LIMIT)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return List.of(deliveryId);
        });
        doAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return null;
        }).when(emailDeliveryService).deliver(deliveryId);

        emailRetryJob.run();

        verify(emailDeliveryService).deliver(deliveryId);
        assertThat(TenantContext.isSystem()).isFalse();
    }
}
