package com.crateo.inventory.core.dto.request.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.inventory.core.constant.stock.StockConstants.MIN_QTY;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Body of {@code POST /stock/write-offs}: stock taken out because it was damaged, expired or lost. Needs the
 * {@code Idempotency-Key} header.
 *
 * @param locationId the location
 * @param productId  the product
 * @param unitId     the unit {@code qty} is in; must be an active unit of the product
 * @param qty        how many of that unit to remove
 * @param reason     why
 */
public record WriteOffReq(
        @NotNull UUID locationId,
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @NotNull @Min(MIN_QTY) @Max(MAX_QTY) Long qty,
        @NotBlank @Size(max = MAX_REASON_LENGTH) String reason
) {
}
