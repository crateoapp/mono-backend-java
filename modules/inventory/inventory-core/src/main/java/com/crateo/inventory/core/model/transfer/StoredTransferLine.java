package com.crateo.inventory.core.model.transfer;

import com.crateo.inventory.core.entity.StockTransferLine;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A transfer line as stored. Also part of the result a send or receipt stores for its idempotency key, so it holds
 * plain values only.
 *
 * @param id              the line
 * @param productId       the product
 * @param enteredUnitId   the unit the quantity was entered in
 * @param enteredQty      how many of that unit were sent
 * @param qtyBaseSent     how much was sent, in base units
 * @param qtyBaseReceived how much arrived, in base units, or {@code null} while in transit
 * @param unitCost        the value of one base unit it travels at, in kobo
 */
public record StoredTransferLine(
        @NonNull UUID id,
        @NonNull UUID productId,
        @NonNull UUID enteredUnitId,
        long enteredQty,
        long qtyBaseSent,
        @Nullable Long qtyBaseReceived,
        @NonNull BigDecimal unitCost
) {

    /**
     * Returns the stored form of {@code line}.
     *
     * @param line the line row
     * @return the line as plain values
     */
    public static @NonNull StoredTransferLine from(@NonNull StockTransferLine line) {
        return new StoredTransferLine(line.getId(), line.getProductId(), line.getEnteredUnitId(),
                line.getEnteredQty(), line.getQtyBaseSent(), line.getQtyBaseReceived(), line.getUnitCost());
    }
}
