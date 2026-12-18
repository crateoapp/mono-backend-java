package com.crateo.inventory.core.dto.request.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Body of {@code POST /stock/adjustments}: stock found or missing when counted. Needs the {@code Idempotency-Key}
 * header.
 *
 * @param locationId the location
 * @param productId  the product
 * @param unitId     the unit {@code qty} is in; must be an active unit of the product
 * @param qty        how many of that unit to add (positive) or remove (negative); not zero
 * @param reason     why
 */
public record AdjustmentReq(
        @NotNull UUID locationId,
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @NotNull @Min(-MAX_QTY) @Max(MAX_QTY) Long qty,
        @NotBlank @Size(max = MAX_REASON_LENGTH) String reason
) {
}
