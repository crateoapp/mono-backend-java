package com.crateo.inventory.core.model.stock;

import com.crateo.inventory.core.entity.StockMovement;
import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A ledger row as stored. Also the result a posting stores for its idempotency key, so it holds plain values only.
 *
 * @param id            the movement
 * @param locationId    the location
 * @param productId     the product
 * @param type          what it is
 * @param qtyBase       the signed change, in base units
 * @param enteredUnitId the unit the quantity was entered in
 * @param enteredQty    the signed quantity in that unit
 * @param unitCost      the value of one base unit, in kobo
 * @param reason        why, or {@code null} when none was given
 * @param reversesId    the movement it reverses, or {@code null}
 * @param sourceType    the kind of document it came from, or {@code null}
 * @param sourceId      the document it came from, or {@code null}
 * @param balanceAfter  the on-hand at the location right after it
 * @param createdBy     the user who posted it
 * @param createdAt     when it was posted
 */
public record StoredMovement(
        @NonNull UUID id,
        @NonNull UUID locationId,
        @NonNull UUID productId,
        @NonNull MovementType type,
        long qtyBase,
        @NonNull UUID enteredUnitId,
        long enteredQty,
        @NonNull BigDecimal unitCost,
        @Nullable String reason,
        @Nullable UUID reversesId,
        @Nullable SourceType sourceType,
        @Nullable UUID sourceId,
        long balanceAfter,
        @NonNull UUID createdBy,
        @NonNull Instant createdAt
) {

    /**
     * Returns the stored form of {@code movement}.
     *
     * @param movement the ledger row
     * @return the movement as plain values
     */
    public static @NonNull StoredMovement from(@NonNull StockMovement movement) {
        return new StoredMovement(movement.getId(), movement.getLocationId(), movement.getProductId(),
                movement.getType(), movement.getQtyBase(), movement.getEnteredUnitId(), movement.getEnteredQty(),
                movement.getUnitCost(), movement.getReason(), movement.getReversesId(), movement.getSourceType(),
                movement.getSourceId(), movement.getBalanceAfter(), movement.getCreatedBy(), movement.getCreatedAt());
    }
}
