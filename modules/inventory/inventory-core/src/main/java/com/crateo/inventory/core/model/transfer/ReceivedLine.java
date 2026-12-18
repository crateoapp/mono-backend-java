package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_RECEIVED_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.MIN_RECEIVED_QTY;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * How much of one product arrived, when it is less than was sent.
 *
 * @param productId the product
 * @param qty       how many arrived, in the unit it was sent in; at most what was sent
 */
public record ReceivedLine(
        @NotNull UUID productId,
        @Min(MIN_RECEIVED_QTY) @Max(MAX_QTY) long qty
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code productId} is null or {@code qty} is out of
     *                                                             range
     */
    public ReceivedLine {
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireBetween(qty, MIN_RECEIVED_QTY, MAX_QTY, FIELD_RECEIVED_QTY);
    }
}
