package com.crateo.inventory.api.event;

import static com.crateo.inventory.api.InventoryApiConstants.AGGREGATE_STOCK;
import static com.crateo.inventory.api.InventoryApiConstants.EVENT_STOCK_MOVEMENT_POSTED;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_BALANCE_AFTER;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_MOVEMENT_ID;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_MOVEMENT_TYPE;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.api.InventoryApiConstants.STOCK_KEY_SEPARATOR;
import static com.crateo.inventory.api.InventoryApiConstants.STOCK_MOVEMENT_POSTED_VERSION;
import static com.crateo.inventory.api.InventoryApiConstants.TOPIC_STOCK_MOVEMENT_POSTED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A stock movement was posted: one product's quantity at one location changed, and this is the on-hand it left.
 * Consumers (low-stock alerts, the stock search index) replace what they hold for the product at the location; the
 * envelope's aggregate version, the balance's, orders the events.
 *
 * @param businessId   the business
 * @param locationId   the location
 * @param productId    the product
 * @param movementId   the ledger row
 * @param type         the {@code MovementType} name, e.g. {@code ADJUSTMENT}
 * @param qtyBase      the signed change, in base units
 * @param balanceAfter the on-hand at {@code locationId}, in base units, right after the movement
 */
public record StockMovementPosted(
        @NotNull UUID businessId,
        @NotNull UUID locationId,
        @NotNull UUID productId,
        @NotNull UUID movementId,
        @NotBlank String type,
        long qtyBase,
        long balanceAfter
) implements DomainEvent {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is null, {@code type} is blank, or
     *                         {@code balanceAfter} is negative
     */
    public StockMovementPosted {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(movementId, FIELD_MOVEMENT_ID);
        Guards.requireNotBlank(type, FIELD_MOVEMENT_TYPE);
        Guards.requireAtLeast(balanceAfter, 0L, FIELD_BALANCE_AFTER);
    }

    @Override
    public @NonNull String eventType() {
        return EVENT_STOCK_MOVEMENT_POSTED;
    }

    @Override
    public int eventVersion() {
        return STOCK_MOVEMENT_POSTED_VERSION;
    }

    @Override
    public @NonNull String aggregateType() {
        return AGGREGATE_STOCK;
    }

    @Override
    public @NonNull String aggregateId() {
        return locationId + STOCK_KEY_SEPARATOR + productId;
    }

    @Override
    public @NonNull String topic() {
        return TOPIC_STOCK_MOVEMENT_POSTED;
    }
}
