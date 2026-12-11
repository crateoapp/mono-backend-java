package com.crateo.notification.core.listener;

import static com.crateo.notification.core.constant.EmailConstants.NOTIFICATION_EMAIL_EXECUTOR;

import com.crateo.notification.core.model.EmailQueuedEvent;
import com.crateo.notification.core.service.EmailDeliveryService;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.constraints.NotNull;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.validation.annotation.Validated;

/**
 * Observes {@code EmailQueuedEvent} and sends the queued email once the transaction that queued it has committed, on
 * the {@code notificationEmailExecutor} pool, so the caller never waits for the mail server. It never fires when that
 * transaction rolls back, so no email goes out for a delivery that was never stored. Anything this misses (a full
 * pool, a stopped instance, a failed send) is picked up by {@code EmailRetryJob}.
 *
 * <p>{@code @Validated}: the constraint below is checked on every call through the Spring proxy.
 */
@Component
@Validated
public class EmailQueuedListener {

    private final EmailDeliveryService emailDeliveryService;

    /**
     * Creates the listener.
     *
     * @param emailDeliveryService sends emails
     */
    public EmailQueuedListener(EmailDeliveryService emailDeliveryService) {
        this.emailDeliveryService = emailDeliveryService;
    }

    /**
     * Sends the email of {@code event} in the system scope: the pool's threads carry no {@code TenantContext}, and
     * {@code email_delivery} is a system table. An exception reaches Spring's handler for uncaught async exceptions,
     * which logs it; the email stays due for {@code EmailRetryJob}.
     *
     * @param event the queued email
     */
    @Async(NOTIFICATION_EMAIL_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEmailQueued(@NotNull EmailQueuedEvent event) {
        TenantContext.runAsSystem(() -> emailDeliveryService.deliver(event.deliveryId()));
    }
}
