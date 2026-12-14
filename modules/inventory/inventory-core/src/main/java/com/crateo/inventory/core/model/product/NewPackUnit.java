package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A pack unit added to an existing product, on top of the version the user last read.
 *
 * @param productId the product
 * @param version   the version the caller last read
 * @param updatedBy the user adding it
 * @param unit      its name, quantity (at least 2) and selling price
 */
public record NewPackUnit(
        @NotNull UUID productId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotNull @Valid NewUnit unit
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code productId}, {@code updatedBy} or
     *                         {@code unit} is null, {@code version} is negative, or the unit holds fewer than 2 base
     *                         units
     */
    public NewPackUnit {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(unit, FIELD_UNIT);
        Guards.requireAtLeast(unit.baseQty(), MIN_PACK_QTY, FIELD_BASE_QTY);
    }
}
