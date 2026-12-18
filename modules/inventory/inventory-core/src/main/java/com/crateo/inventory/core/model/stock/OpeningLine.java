package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One product counted at a location for the first time.
 *
 * @param productId the product
 * @param unitId    the unit {@code qty} and {@code unitCost} are in
 * @param qty       how many of that unit are there
 * @param unitCost  what one of that unit cost, in kobo
 */
public record OpeningLine(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(MIN_QTY) @Max(MAX_QTY) long qty,
        @Min(MIN_AMOUNT) long unitCost
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is
     *                                                             null, {@code qty} is out of range or
     *                                                             {@code unitCost} is negative
     */
    public OpeningLine {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireBetween(qty, MIN_QTY, MAX_QTY, FIELD_QTY);
        Guards.requireAtLeast(unitCost, MIN_AMOUNT, FIELD_UNIT_COST);
    }
}
