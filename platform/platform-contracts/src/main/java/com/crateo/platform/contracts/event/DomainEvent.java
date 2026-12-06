package com.crateo.platform.contracts.event;

/**
 * Implemented by every event payload record. Event classes live in the producer's {@code -api}, so
 * consumers compile against them.
 */
public interface DomainEvent {

    /**
     * Returns the event type name, e.g. {@code InvoiceIssued}.
     *
     * @return the event type
     */
    String eventType();

    /**
     * Returns the payload schema version; it matches the {@code v<n>} suffix of {@code topic()}.
     *
     * @return the schema version, at least {@code 1}
     */
    int eventVersion();

    /**
     * Returns the aggregate type, e.g. {@code Invoice}.
     *
     * @return the aggregate type
     */
    String aggregateType();

    /**
     * Returns the aggregate ID used as the Kafka key, e.g. an invoice ID or {@code locationId:productId}.
     *
     * @return the aggregate ID
     */
    String aggregateId();

    /**
     * Returns the topic, built with {@code Topics.name(...)}, e.g. {@code crateo.order.invoice-issued.v1}.
     *
     * @return the topic name
     */
    String topic();
}
