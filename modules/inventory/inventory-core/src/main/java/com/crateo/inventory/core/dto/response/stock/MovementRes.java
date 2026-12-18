package com.crateo.inventory.core.dto.response.stock;

import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.inventory.core.model.stock.StoredMovement;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A stock movement in the bodies of the {@code /stock} routes. The cost is left out for users without
 * {@code COST_VIEW}; the users are AuthModule user IDs.
 *
 * @param id            the movement
 * @param locationId    the location
 * @param productId     the product
 * @param type          what it is
 * @param qtyBase       the signed change, in base units
 * @param enteredUnitId the unit the quantity was entered in
 * @param enteredQty    the signed quantity in that unit
 * @param unitCost      the value of one base unit, in kobo, or {@code null} when hidden
 * @param reason        why, or {@code null} when none was given
 * @param reversesId    the movement it reverses, or {@code null}
 * @param sourceType    the kind of document it came from, e.g. a transfer, or {@code null}
 * @param sourceId      the document it came from, or {@code null}
 * @param balanceAfter  the on-hand at the location right after it, in base units
 * @param createdBy     the user who posted it
 * @param createdAt     when it was posted
 */
public record MovementRes(
        @NonNull UUID id,
        @NonNull UUID locationId,
        @NonNull UUID productId,
        @NonNull MovementType type,
        long qtyBase,
        @NonNull UUID enteredUnitId,
        long enteredQty,
        @Nullable BigDecimal unitCost,
        @Nullable String reason,
        @Nullable UUID reversesId,
        @Nullable SourceType sourceType,
        @Nullable UUID sourceId,
        long balanceAfter,
        @NonNull UUID createdBy,
        @NonNull Instant createdAt
) {

    /**
     * Returns the response for {@code stored}, with its cost only when {@code showCost}.
     *
     * @param stored   the stored movement
     * @param showCost whether the user may see costs
     * @return the response
     */
    public static @NonNull MovementRes from(@NonNull StoredMovement stored, boolean showCost) {
        return new MovementRes(stored.id(), stored.locationId(), stored.productId(), stored.type(), stored.qtyBase(),
                stored.enteredUnitId(), stored.enteredQty(), showCost ? stored.unitCost() : null, stored.reason(),
                stored.reversesId(), stored.sourceType(), stored.sourceId(), stored.balanceAfter(), stored.createdBy(),
                stored.createdAt());
    }
}
