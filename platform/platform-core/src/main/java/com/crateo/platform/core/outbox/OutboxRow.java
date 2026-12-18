package com.crateo.platform.core.outbox;

import com.crateo.platform.contracts.event.EventEnvelope;

/**
 * One row to insert into {@code outbox_event}: the envelope and its JSON, with the topic Debezium routes it to.
 *
 * @param topic       the topic
 * @param envelope    the envelope, for the routing columns
 * @param payloadJson the envelope as JSON, stored as {@code payload}
 */
record OutboxRow(String topic, EventEnvelope<?> envelope, String payloadJson) {
}
