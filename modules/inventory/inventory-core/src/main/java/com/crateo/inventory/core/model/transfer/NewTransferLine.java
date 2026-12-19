package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_BASE_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * A line of a transfer being sent, with its quantity in base units and the cost it travels at.
 *
 * @param productId  the product
 * @param unitId     the unit it was entered in
 * @param enteredQty how many of that unit
 * @param qtyBase    the same quantity in base units
 * @param unitCost   the value of one base unit, in kobo, at the time of sending
 */
public record NewTransferLine(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(MIN_QTY) @Max(MAX_QTY) long enteredQty,
        @Min(MIN_QTY) @Max(MAX_BASE_QTY) long qtyBase,
        @NotNull BigDecimal unitCost
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a value
     *                                                             is null or a quantity is out of range
     */
    public NewTransferLine {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireBetween(enteredQty, MIN_QTY, MAX_QTY, FIELD_QTY);
        Guards.requireBetween(qtyBase, MIN_QTY, MAX_BASE_QTY, FIELD_QTY);
        Guards.requireNonNull(unitCost, FIELD_UNIT_COST);
    }
}
