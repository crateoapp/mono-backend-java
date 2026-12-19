package com.crateo.inventory.core.dto.request.transfer;

import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One line of {@code POST /stock/transfers}: a product to send.
 *
 * @param productId the product
 * @param unitId    the unit {@code qty} is in; must be an active unit of the product
 * @param qty       how many of that unit to send
 */
public record TransferLineReq(
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @NotNull @Min(MIN_QTY) @Max(MAX_QTY) Long qty
) {
}
