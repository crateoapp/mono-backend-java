package com.crateo.inventory.core.dto.response.transfer;

import com.crateo.inventory.core.model.transfer.StoredTransferLine;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A line of a stock transfer. The cost is left out for users without {@code COST_VIEW}.
 *
 * @param id              the line
 * @param productId       the product
 * @param enteredUnitId   the unit the quantity was entered in
 * @param enteredQty      how many of that unit were sent
 * @param qtyBaseSent     how much was sent, in base units
 * @param qtyBaseReceived how much arrived, in base units, or {@code null} while in transit
 * @param unitCost        the value of one base unit it travels at, in kobo, or {@code null} when hidden
 */
public record TransferLineRes(
        @NonNull UUID id,
        @NonNull UUID productId,
        @NonNull UUID enteredUnitId,
        long enteredQty,
        long qtyBaseSent,
        @Nullable Long qtyBaseReceived,
        @Nullable BigDecimal unitCost
) {

    /**
     * Returns the response for {@code stored}, with its cost only when {@code showCost}.
     *
     * @param stored   the stored line
     * @param showCost whether the user may see costs
     * @return the response
     */
    public static @NonNull TransferLineRes from(@NonNull StoredTransferLine stored, boolean showCost) {
        return new TransferLineRes(stored.id(), stored.productId(), stored.enteredUnitId(), stored.enteredQty(),
                stored.qtyBaseSent(), stored.qtyBaseReceived(), showCost ? stored.unitCost() : null);
    }
}
