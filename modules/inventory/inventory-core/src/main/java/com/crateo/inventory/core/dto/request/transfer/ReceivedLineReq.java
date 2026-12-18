package com.crateo.inventory.core.dto.request.transfer;

import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MIN_RECEIVED_QTY;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A product that arrived short, in the body of
 * {@code POST /stock/locations/{locationId}/transfers/{transferId}/receipt}.
 *
 * @param productId the product
 * @param qty       how many arrived, in the unit it was sent in; at most what was sent, and zero when none arrived
 */
public record ReceivedLineReq(
        @NotNull UUID productId,
        @NotNull @Min(MIN_RECEIVED_QTY) @Max(MAX_QTY) Long qty
) {
}
