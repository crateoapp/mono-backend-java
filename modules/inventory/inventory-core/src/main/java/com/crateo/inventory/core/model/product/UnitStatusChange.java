package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A deactivation or reactivation of one unit of a product, on top of the version the user last read.
 *
 * @param productId the product
 * @param unitId    the unit
 * @param version   the version the caller last read
 * @param updatedBy the user making the change
 * @param active    whether the product may be bought and sold in it from now on
 */
public record UnitStatusChange(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        boolean active
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID or {@code updatedBy} is null, or
     *                         {@code version} is negative
     */
    public UnitStatusChange {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
    }
}
