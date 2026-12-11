package com.crateo.notification.core.enums;

/**
 * Where an email delivery is, stored by name in {@code email_delivery.status}.
 */
public enum EmailDeliveryStatus {

    /** Waiting to be sent, first or again, once {@code next_attempt_at} has passed. */
    PENDING,

    /** Claimed by a sender until {@code next_attempt_at}; past that, the sender is presumed dead and it is due. */
    SENDING,

    /** Accepted by the mail server. Final. */
    SENT,

    /** Given up on, after a permanent error or the last retry. Final. */
    FAILED
}
