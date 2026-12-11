package com.crateo.notification.core.job;

import static com.crateo.notification.core.constant.EmailConstants.DUE_STATUSES;
import static com.crateo.notification.core.constant.EmailConstants.EMAIL_RETRY_JOB_NAME;

import com.crateo.notification.core.config.NotificationProperties;
import com.crateo.notification.core.repo.EmailDeliveryRepo;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.core.job.ScheduledCronJob;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/**
 * Sends every email that is due: retries after a temporary failure, emails the after-commit pool rejected, and
 * emails whose sender stopped mid-send (their claim has run out). Runs every minute by default; every instance
 * schedules it and the platform's Redis lock lets only one run it. It works in batches of the oldest due emails, along
 * the {@code (status, next_attempt_at)} index, and stops after {@code max-batches-per-run}; whatever is left waits for
 * the next run. Each email is claimed before it is sent, so a run never sends one the after-commit pool is sending.
 */
@Component
public class EmailRetryJob extends ScheduledCronJob {

    private static final Logger log = LoggerFactory.getLogger(EmailRetryJob.class);

    private final Clock clock;
    private final NotificationProperties.Retry settings;
    private final EmailDeliveryRepo emailDeliveryRepo;
    private final EmailDeliveryService emailDeliveryService;

    /**
     * Creates the job.
     *
     * @param clock                the clock that decides what is due
     * @param properties           the notification settings, for the schedule, batch sizes and lock
     * @param emailDeliveryRepo    finds due emails
     * @param emailDeliveryService sends them
     * @throws java.time.DateTimeException when {@code crateo.notification.email.retry.zone} is not a valid time zone
     */
    public EmailRetryJob(
            Clock clock,
            NotificationProperties properties,
            EmailDeliveryRepo emailDeliveryRepo,
            EmailDeliveryService emailDeliveryService
    ) {
        super(properties.email().retry().cron(), ZoneId.of(properties.email().retry().zone()),
                properties.email().retry().lock().ttl(), properties.email().retry().lock().attempts(),
                properties.email().retry().lock().retryDelay(), properties.email().retry().lock().retryMultiplier());
        this.clock = clock;
        this.settings = properties.email().retry();
        this.emailDeliveryRepo = emailDeliveryRepo;
        this.emailDeliveryService = emailDeliveryService;
    }

    @NonNull
    @Override
    public String name() {
        return EMAIL_RETRY_JOB_NAME;
    }

    /**
     * Runs as system, since {@code email_delivery} is a system table: reads up to {@code batch-size} due IDs and sends
     * each, until a batch comes back short or {@code max-batches-per-run} is reached.
     */
    @Override
    public void run() {
        TenantContext.runAsSystem(() -> {
            int total = 0;
            for (int batches = 0; batches < settings.maxBatchesPerRun(); batches++) {
                List<UUID> due = emailDeliveryRepo.findDueIds(DUE_STATUSES, clock.instant(),
                        Limit.of(settings.batchSize()));
                due.forEach(this::deliver);
                total += due.size();
                if (due.size() < settings.batchSize()) {
                    break;
                }
            }
            log.debug("Email retry handled {} due emails", total);
        });
    }

    /**
     * Sends one due email. A database failure is logged and skips only this email, which stays due for a later run.
     *
     * @param deliveryId the due email
     */
    private void deliver(UUID deliveryId) {
        try {
            emailDeliveryService.deliver(deliveryId);
        } catch (DataAccessException e) {
            log.error("Email retry of {} failed; a later run retries it", deliveryId, e);
        }
    }
}
