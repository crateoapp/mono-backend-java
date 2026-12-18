package com.crateo.inventory.core.dto.request.stock;

import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /stock/locations/{locationId}/movements/{movementId}/reversal}. Needs the
 * {@code Idempotency-Key} header.
 *
 * @param reason why the movement is reversed, or {@code null} for no reason
 */
public record ReversalReq(@Nullable @Size(max = MAX_REASON_LENGTH) String reason) {
}
