package com.crateo.platform.contracts.event;

import java.util.regex.Pattern;

/**
 * Constants for events and topics: the topic name format, the kebab-case shape of its parts, the lowest valid
 * versions, and the {@code EventEnvelope} field names.
 */
public final class EventConstants {

    /** Topic name template: {@code crateo.<module>.<event>.v<n>}. */
    public static final String TOPIC_FORMAT = "crateo.%s.%s.v%d";

    /**
     * Lower-case kebab-case, used for the module and event parts of a topic name. Possessive quantifiers
     * ({@code *+}, {@code ++}) stop backtracking, so long inputs cannot overflow the stack; they match the
     * same strings because {@code [a-z0-9]} never matches {@code -}. A string so {@code @Pattern} can use it.
     */
    public static final String KEBAB_CASE_REGEX = "[a-z][a-z0-9]*+(?:-[a-z0-9]++)*+";

    /** Compiled {@code KEBAB_CASE_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern KEBAB_CASE = Pattern.compile(KEBAB_CASE_REGEX);

    /** Lowest valid event schema version. */
    public static final int MIN_EVENT_VERSION = 1;

    /** Lowest valid aggregate version (JPA {@code @Version} starts at zero). */
    public static final long MIN_AGGREGATE_VERSION = 0L;

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_MODULE = "module";
    public static final String FIELD_EVENT = "event";
    public static final String FIELD_EVENT_ID = "eventId";
    public static final String FIELD_EVENT_TYPE = "eventType";
    public static final String FIELD_EVENT_VERSION = "eventVersion";
    public static final String FIELD_OCCURRED_AT = "occurredAt";
    public static final String FIELD_AGGREGATE_TYPE = "aggregateType";
    public static final String FIELD_AGGREGATE_ID = "aggregateId";
    public static final String FIELD_AGGREGATE_VERSION = "aggregateVersion";
    public static final String FIELD_PAYLOAD = "payload";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private EventConstants() {
    }
}
