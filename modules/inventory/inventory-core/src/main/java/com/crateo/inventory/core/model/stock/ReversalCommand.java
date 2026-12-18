package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_MOVEMENT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The reversal of one adjustment or write-off.
 *
 * @param locationId     the location the movement was posted at
 * @param movementId     the movement to reverse
 * @param userId         the user reversing it
 * @param idempotencyKey the request's key
 * @param reason         why, or {@code null} when none was given
 */
public record ReversalCommand(
        @NotNull UUID locationId,
        @NotNull UUID movementId,
        @NotNull UUID userId,
        @NotNull IdempotencyKey idempotencyKey,
        @Nullable @Size(max = MAX_REASON_LENGTH) String reason
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an ID or
     *                                                             the key is null, or {@code reason} is too long
     */
    public ReversalCommand {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(movementId, FIELD_MOVEMENT_ID);
        Guards.requireNonNull(userId, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        if (Objects.nonNull(reason)) {
            Guards.requireMaxLength(reason, MAX_REASON_LENGTH, FIELD_REASON);
        }
    }
}
