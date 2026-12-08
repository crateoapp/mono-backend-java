package com.crateo.platform.contracts.event;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_OCCURRED_AT;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_PAYLOAD;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.MIN_EVENT_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The JSON envelope written to {@code outbox_event.payload} and published to Kafka by Debezium.
 * Consumers deduplicate on {@code eventId} and restore the tenant from {@code businessId}.
 *
 * @param eventId          UUIDv7 of this event; the consumer dedupe key
 * @param eventType        e.g. {@code InvoiceIssued}
 * @param eventVersion     payload schema version, at least {@code 1}
 * @param occurredAt       when the change happened (UTC)
 * @param businessId       the tenant that owns the change
 * @param aggregateType    e.g. {@code Invoice}
 * @param aggregateId      the Kafka key, e.g. an invoice ID or {@code locationId:productId}
 * @param aggregateVersion the aggregate's version after the change, at least {@code 0}
 * @param actorUserId      the user who caused the change, or {@code null} for system actions
 * @param traceId          the trace ID, or {@code null} when tracing is off
 * @param payload          the event body
 * @param <P>              the payload type
 */
public record EventEnvelope<P>(
        @NotNull UUID eventId,
        @NotBlank String eventType,
        @Min(MIN_EVENT_VERSION) int eventVersion,
        @NotNull Instant occurredAt,
        @NotNull UUID businessId,
        @NotBlank String aggregateType,
        @NotBlank String aggregateId,
        @Min(MIN_AGGREGATE_VERSION) long aggregateVersion,
        @Nullable UUID actorUserId,
        @Nullable String traceId,
        @NotNull P payload
) {

    /**
     * Validates every required component; {@code actorUserId} and {@code traceId} may be null.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a required component is null or
     *                         blank, {@code eventVersion} is below {@code 1}, or {@code aggregateVersion}
     *                         is negative
     */
    public EventEnvelope {
        Guards.requireNonNull(eventId, FIELD_EVENT_ID);
        Guards.requireNotBlank(eventType, FIELD_EVENT_TYPE);
        Guards.requireAtLeast(eventVersion, MIN_EVENT_VERSION, FIELD_EVENT_VERSION);
        Guards.requireNonNull(occurredAt, FIELD_OCCURRED_AT);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(aggregateType, FIELD_AGGREGATE_TYPE);
        Guards.requireNotBlank(aggregateId, FIELD_AGGREGATE_ID);
        Guards.requireAtLeast(aggregateVersion, MIN_AGGREGATE_VERSION, FIELD_AGGREGATE_VERSION);
        Guards.requireNonNull(payload, FIELD_PAYLOAD);
    }

    /**
     * Wraps {@code payload} in a new envelope with a fresh UUIDv7 {@code eventId}. Event type, version
     * and aggregate fields come from the payload. The caller passes {@code occurredAt} from its own
     * clock, so tests stay deterministic.
     *
     * @param payload          the event body
     * @param tenant           the tenant that owns the change
     * @param aggregateVersion the aggregate's version after the change
     * @param occurredAt       when the change happened
     * @param actorUserId      the acting user, or {@code null} for system actions
     * @param traceId          the trace ID, or {@code null}
     * @param <E>              the payload type
     * @return the new envelope
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code payload} or {@code tenant}
     *                         is null, or the resulting envelope is invalid
     */
    public static <E extends DomainEvent> EventEnvelope<E> wrap(
            @NotNull E payload,
            @NotNull TenantId tenant,
            @Min(MIN_AGGREGATE_VERSION) long aggregateVersion,
            @NotNull Instant occurredAt,
            @Nullable UUID actorUserId,
            @Nullable String traceId
    ) {
        Guards.requireNonNull(payload, FIELD_PAYLOAD);
        Guards.requireNonNull(tenant, FIELD_BUSINESS_ID);
        return new EventEnvelope<>(
                Ids.newId(),
                payload.eventType(),
                payload.eventVersion(),
                occurredAt,
                tenant.value(),
                payload.aggregateType(),
                payload.aggregateId(),
                aggregateVersion,
                actorUserId,
                traceId,
                payload
        );
    }
}
