package com.crateo.platform.core.outbox;

import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * An event with the version of its aggregate after the change, one item of {@code OutboxWriter.writeAll}.
 *
 * @param event            the event
 * @param aggregateVersion the aggregate's version after the change
 */
public record VersionedEvent(
        @NotNull DomainEvent event,
        @Min(MIN_AGGREGATE_VERSION) long aggregateVersion
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code event} is null or
     *                         {@code aggregateVersion} is negative
     */
    public VersionedEvent {
        Guards.requireNonNull(event, FIELD_EVENT);
        Guards.requireAtLeast(aggregateVersion, MIN_AGGREGATE_VERSION, FIELD_AGGREGATE_VERSION);
    }
}
