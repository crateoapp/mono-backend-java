package com.crateo.inventory.core.dto.request.stock;

import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One line of {@code POST /stock/openings}: a product counted for the first time.
 *
 * @param productId the product
 * @param unitId    the unit {@code qty} and {@code unitCost} are in; must be an active unit of the product
 * @param qty       how many of that unit are there
 * @param unitCost  what one of that unit cost, in kobo
 */
public record OpeningLineReq(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @NotNull @Min(MIN_QTY) @Max(MAX_QTY) Long qty,
        @NotNull @Min(MIN_AMOUNT) Long unitCost
) {
}
