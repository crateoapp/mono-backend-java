package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.DETAIL_ZERO_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * A correction of one product's stock at a location: an adjustment, up or down, or a write-off, which only takes
 * stock out.
 *
 * @param locationId     the location
 * @param userId         the user making it
 * @param idempotencyKey the request's key
 * @param productId      the product
 * @param unitId         the unit {@code qty} is in
 * @param qty            how many of that unit; signed for an adjustment, positive for a write-off; never zero
 * @param reason         why
 */
public record StockChange(
        @NotNull UUID locationId,
        @NotNull UUID userId,
        @NotNull IdempotencyKey idempotencyKey,
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @Min(-MAX_QTY) @Max(MAX_QTY) long qty,
        @NotBlank @Size(max = MAX_REASON_LENGTH) String reason
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a value is null, {@code qty} is zero or out
     *                         of range, or {@code reason} is blank or too long
     */
    public StockChange {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(userId, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        Guards.requireBetween(qty, -MAX_QTY, MAX_QTY, FIELD_QTY);
        if (qty == 0) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED, DETAIL_ZERO_QTY);
        }
        Guards.requireNotBlank(reason, FIELD_REASON);
        Guards.requireMaxLength(reason, MAX_REASON_LENGTH, FIELD_REASON);
    }
}
