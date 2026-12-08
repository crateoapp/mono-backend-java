package com.crateo.platform.core.outbox;

/**
 * Constants for the outbox and processed-event markers: column sizes, insert statements and field names.
 */
public final class OutboxConstants {

    /** Column sizes of {@code outbox_event} and {@code processed_event} (see the platform changelogs). */
    public static final int MAX_AGGREGATE_TYPE_LENGTH = 64;
    public static final int MAX_AGGREGATE_ID_LENGTH = 64;
    public static final int MAX_EVENT_TYPE_LENGTH = 128;
    public static final int MAX_TOPIC_LENGTH = 255;
    public static final int MAX_CONSUMER_LENGTH = 128;
    public static final String INSERT_OUTBOX_EVENT_SQL = "INSERT INTO outbox_event (event_id, business_id, "
            + "aggregate_type, aggregate_id, event_type, topic, payload, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    public static final String INSERT_PROCESSED_EVENT_SQL =
            "INSERT INTO processed_event (event_id, consumer, processed_at) VALUES (?, ?, ?)";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_EVENT = "event";
    public static final String FIELD_TOPIC = "topic";
    public static final String FIELD_CONSUMER = "consumer";
    public static final String FIELD_CURRENT_ACTOR = "currentActor";

    /**
     * Not instantiable.
     */
    private OutboxConstants() {
    }
}
