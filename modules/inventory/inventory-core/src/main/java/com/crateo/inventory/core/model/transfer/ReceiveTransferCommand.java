package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_TRANSFER_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_PRODUCT_REPEATED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_LINES;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MAX_TRANSFER_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * The receiving location confirms a transfer. Everything sent counts as received, except the products in
 * {@code shortLines}.
 *
 * @param locationId     the receiving location
 * @param transferId     the transfer
 * @param userId         the user receiving it
 * @param idempotencyKey the request's key
 * @param shortLines     the products that arrived short, each once; may be empty
 */
public record ReceiveTransferCommand(
        @NotNull UUID locationId,
        @NotNull UUID transferId,
        @NotNull UUID userId,
        @NotNull IdempotencyKey idempotencyKey,
        @NotNull @Size(max = MAX_TRANSFER_LINES) List<@NotNull @Valid ReceivedLine> shortLines
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a value
     *                                                             is null, {@code shortLines} has too many lines, or
     *                                                             a product is repeated
     */
    public ReceiveTransferCommand {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(transferId, FIELD_TRANSFER_ID);
        Guards.requireNonNull(userId, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(shortLines, FIELD_LINES);
        Guards.requireBetween(shortLines.size(), 0, MAX_TRANSFER_LINES, FIELD_LINES);
        Guards.requireDistinct(shortLines, ReceivedLine::productId, DETAIL_PRODUCT_REPEATED);
    }
}
