package com.crateo.order.core.model;

import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PRODUCT_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_UNIT_COST_MINOR;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One line a user asks for on a purchase order, before its product and unit are looked up.
 *
 * @param productId     the product
 * @param unitId        the unit of that product the quantity is counted in
 * @param quantity      how many of the unit
 * @param unitCostMinor kobo per unit, VAT excluded
 * @param vatClass      how VAT applies, or {@code null} for the product's own class
 */
public record PurchaseOrderLineInput(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(MIN_QUANTITY) @Max(MAX_QUANTITY) long quantity,
        @Min(MIN_UNIT_COST_MINOR) @Max(MAX_UNIT_COST_MINOR) long unitCostMinor,
        @Nullable VatClass vatClass
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is null, or {@code quantity} or
     *                         {@code unitCostMinor} is outside its limits
     */
    public PurchaseOrderLineInput {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireBetween(quantity, MIN_QUANTITY, MAX_QUANTITY, FIELD_QUANTITY);
        Guards.requireBetween(unitCostMinor, MIN_UNIT_COST_MINOR, MAX_UNIT_COST_MINOR, FIELD_UNIT_COST_MINOR);
    }
}
