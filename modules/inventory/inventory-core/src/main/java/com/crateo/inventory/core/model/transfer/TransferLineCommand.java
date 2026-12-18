package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One product to send in a transfer.
 *
 * @param productId the product
 * @param unitId    the unit {@code qty} is in
 * @param qty       how many of that unit to send
 */
public record TransferLineCommand(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(MIN_QTY) @Max(MAX_QTY) long qty
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID is
     *                                                             null or {@code qty} is out of range
     */
    public TransferLineCommand {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireBetween(qty, MIN_QTY, MAX_QTY, FIELD_QTY);
    }
}
