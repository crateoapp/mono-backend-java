package com.crateo.inventory.core.dto.request.transfer;

import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /stock/locations/{locationId}/transfers/{transferId}/receipt}. Everything sent counts as
 * received, except the products in {@code shortLines}. Needs the {@code Idempotency-Key} header.
 *
 * @param shortLines the products that arrived short, each once; {@code null} or empty when all arrived
 */
public record ReceiveTransferReq(
        @Nullable @Size(max = MAX_TRANSFER_LINES) List<@Valid ReceivedLineReq> shortLines
) {
}
