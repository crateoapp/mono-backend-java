package com.crateo.notification.core.model;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Published in-process by {@code EmailDeliveryService.queue} inside its transaction; {@code EmailQueuedListener}
 * sends the email once that transaction commits. It carries only the ID, never the recipient or parameters. Built only
 * by the service from an ID it just generated, so its constraint is documentation.
 *
 * @param deliveryId the queued {@code email_delivery} row
 */
public record EmailQueuedEvent(@NotNull UUID deliveryId) {
}
