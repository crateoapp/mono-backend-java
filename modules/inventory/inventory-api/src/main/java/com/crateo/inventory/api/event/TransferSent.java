package com.crateo.inventory.api.event;

import static com.crateo.inventory.api.InventoryApiConstants.AGGREGATE_TRANSFER;
import static com.crateo.inventory.api.InventoryApiConstants.EVENT_TRANSFER_SENT;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_FROM_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_LINE_COUNT;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TO_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TRANSFER_ID;
import static com.crateo.inventory.api.InventoryApiConstants.TOPIC_TRANSFER_SENT;
import static com.crateo.inventory.api.InventoryApiConstants.TRANSFER_SENT_VERSION;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * Stock left one location for another and is in transit until the receiving location confirms it. The receiving
 * location is told from this event.
 *
 * @param businessId     the business
 * @param transferId     the transfer
 * @param fromLocationId the location the stock left
 * @param toLocationId   the location it is going to
 * @param lineCount      how many products it carries
 */
public record TransferSent(
        @NotNull UUID businessId,
        @NotNull UUID transferId,
        @NotNull UUID fromLocationId,
        @NotNull UUID toLocationId,
        int lineCount
) implements DomainEvent {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is null or {@code lineCount} is not
     *                         positive
     */
    public TransferSent {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(transferId, FIELD_TRANSFER_ID);
        Guards.requireNonNull(fromLocationId, FIELD_FROM_LOCATION_ID);
        Guards.requireNonNull(toLocationId, FIELD_TO_LOCATION_ID);
        Guards.requireAtLeast(lineCount, 1, FIELD_LINE_COUNT);
    }

    @Override
    public @NonNull String eventType() {
        return EVENT_TRANSFER_SENT;
    }

    @Override
    public int eventVersion() {
        return TRANSFER_SENT_VERSION;
    }

    @Override
    public @NonNull String aggregateType() {
        return AGGREGATE_TRANSFER;
    }

    @Override
    public @NonNull String aggregateId() {
        return transferId.toString();
    }

    @Override
    public @NonNull String topic() {
        return TOPIC_TRANSFER_SENT;
    }
}
