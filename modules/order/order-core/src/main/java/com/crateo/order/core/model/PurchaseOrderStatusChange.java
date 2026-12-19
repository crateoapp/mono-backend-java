package com.crateo.order.core.model;

import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PURCHASE_ORDER_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A request to send or cancel a purchase order, which one it is follows from the method it is passed to.
 *
 * @param purchaseOrderId the purchase order
 * @param version         the version the caller read
 * @param updatedBy       the user making the change
 */
public record PurchaseOrderStatusChange(
        @NotNull UUID purchaseOrderId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is null or {@code version} is negative
     */
    public PurchaseOrderStatusChange {
        Guards.requireNonNull(purchaseOrderId, FIELD_PURCHASE_ORDER_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
    }
}
