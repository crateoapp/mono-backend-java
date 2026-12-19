package com.crateo.inventory.api.dto.result;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_BASE_QTY;
import static com.crateo.inventory.api.InventoryApiConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.api.InventoryApiConstants.MIN_BASE_QTY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One unit of a product, as {@code ProductSummary} lists it.
 *
 * @param unitId  the unit
 * @param name    its name, e.g. {@code Carton}
 * @param baseQty how many base units it holds; 1 for the base unit
 * @param active  whether new documents may use it
 */
public record UnitSummary(
        @NotNull UUID unitId,
        @NotBlank String name,
        @Min(MIN_BASE_QTY) long baseQty,
        boolean active
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code unitId} is null, {@code name} is
     *                         blank or {@code baseQty} is below {@code MIN_BASE_QTY}
     */
    public UnitSummary {
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireAtLeast(baseQty, MIN_BASE_QTY, FIELD_BASE_QTY);
    }
}
