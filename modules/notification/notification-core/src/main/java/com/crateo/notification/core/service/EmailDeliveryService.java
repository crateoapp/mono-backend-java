package com.crateo.notification.core.service;

import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Queues and sends emails. {@code email_delivery} is a system table, so callers run every call inside
 * {@code TenantContext.runAsSystem}, entered before any transaction starts; {@code queue}'s idempotency record is
 * then kept under the system tenant.
 *
 * <p>An email is tried once after its queuing transaction commits ({@code EmailQueuedListener}), then by
 * {@code EmailRetryJob} whenever it is due again. Either sender must first claim it, a conditional update that only
 * one of them can win, so it is never sent twice at once. A claim lasts {@code crateo.notification.email.lease}; a
 * sender that dies mid-send leaves it to be claimed again when the lease runs out.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface EmailDeliveryService {

    /**
     * Queues {@code command}'s email in one {@code @NotificationTransactional} transaction, once per
     * {@code command.idempotencyKey()}: the first call stores a {@code PENDING} delivery with a new UUIDv7, its
     * parameters as JSON and its first attempt due now, then publishes an {@code EmailQueuedEvent} that sends it
     * after commit. A repeat with the same command returns the first delivery's ID and stores and publishes nothing.
     *
     * @param command what to send
     * @return the queued delivery
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when no {@code TenantContext} scope is active
     */
    SendEmailResult queue(@NotNull @Valid SendEmailCommand command);

    /**
     * Sends delivery {@code deliveryId} if it is due: claims it (now {@code SENDING}, one more attempt, due again
     * when the lease ends), renders it, and hands it to the mail server outside any transaction. Then:
     * <ul>
     *   <li>accepted: {@code SENT}, and its parameters are cleared;</li>
     *   <li>a temporary failure (the server refused, timed out or rejected the login) with retries left:
     *       {@code PENDING} again, due after the next {@code retry-delays} wait;</li>
     *   <li>a temporary failure on the last attempt, or a permanent one (a malformed message or a template that does
     *       not render): {@code FAILED}, and its parameters are cleared.</li>
     * </ul>
     * Does nothing when the delivery is not due, e.g. sent already or claimed by another sender. Each change is its
     * own short transaction, so this must not be called inside one. The failure is recorded in {@code last_error},
     * never logged, since it may hold the recipient's address.
     *
     * @param deliveryId the delivery to send
     * @throws ConstraintViolationException when {@code deliveryId} is null
     * @throws IllegalStateException        when a claimed delivery has vanished or has no parameters, which only a
     *                                      manual edit can cause; it is claimed again when its lease ends
     */
    void deliver(@NotNull UUID deliveryId);
}
