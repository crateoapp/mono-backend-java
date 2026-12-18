package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_LINES;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_OPENING_LINES;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * The first count of some products at a location.
 *
 * @param locationId     the location
 * @param userId         the user counting
 * @param idempotencyKey the request's key
 * @param lines          the products counted, each once
 */
public record OpeningCommand(
        @NotNull UUID locationId,
        @NotNull UUID userId,
        @NotNull IdempotencyKey idempotencyKey,
        @NotEmpty @Size(max = MAX_OPENING_LINES) List<@NotNull @Valid OpeningLine> lines
) {

    /**
     * Validates the record.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a value
     *                                                             is null or {@code lines} has no line or too many
     */
    public OpeningCommand {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(userId, FIELD_CREATED_BY);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(lines, FIELD_LINES);
        Guards.requireBetween(lines.size(), 1, MAX_OPENING_LINES, FIELD_LINES);
    }
}
