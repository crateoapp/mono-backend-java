package com.crateo.inventory.api.event;

import static com.crateo.inventory.api.InventoryApiConstants.AGGREGATE_TRANSFER;
import static com.crateo.inventory.api.InventoryApiConstants.EVENT_TRANSFER_RECEIVED;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_FROM_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_LINES_WITH_LOSS;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TO_LOCATION_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TRANSFER_ID;
import static com.crateo.inventory.api.InventoryApiConstants.TOPIC_TRANSFER_RECEIVED;
import static com.crateo.inventory.api.InventoryApiConstants.TRANSFER_RECEIVED_VERSION;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * The receiving location confirmed a transfer. When {@code linesWithLoss} is above zero, some stock did not arrive
 * and was written off as a transit loss; the owner is told from this event.
 *
 * @param businessId     the business
 * @param transferId     the transfer
 * @param fromLocationId the location the stock left
 * @param toLocationId   the location that received it
 * @param linesWithLoss  how many products arrived short
 */
public record TransferReceived(
        @NotNull UUID businessId,
        @NotNull UUID transferId,
        @NotNull UUID fromLocationId,
        @NotNull UUID toLocationId,
        int linesWithLoss
) implements DomainEvent {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is null or {@code linesWithLoss} is
     *                         negative
     */
    public TransferReceived {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(transferId, FIELD_TRANSFER_ID);
        Guards.requireNonNull(fromLocationId, FIELD_FROM_LOCATION_ID);
        Guards.requireNonNull(toLocationId, FIELD_TO_LOCATION_ID);
        Guards.requireAtLeast(linesWithLoss, 0, FIELD_LINES_WITH_LOSS);
    }

    @Override
    public @NonNull String eventType() {
        return EVENT_TRANSFER_RECEIVED;
    }

    @Override
    public int eventVersion() {
        return TRANSFER_RECEIVED_VERSION;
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
        return TOPIC_TRANSFER_RECEIVED;
    }
}
