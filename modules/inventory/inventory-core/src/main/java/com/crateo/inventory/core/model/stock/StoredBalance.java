package com.crateo.inventory.core.model.stock;

import com.crateo.inventory.core.entity.StockBalance;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A product's stock at a location, in base units.
 *
 * @param id         the balance row
 * @param locationId the location
 * @param productId  the product
 * @param onHand     the quantity held
 * @param reserved   the part held for open orders
 */
public record StoredBalance(@NonNull UUID id, @NonNull UUID locationId, @NonNull UUID productId, long onHand,
                            long reserved) {

    /**
     * Returns the stored form of {@code balance}.
     *
     * @param balance the balance row
     * @return the balance as plain values
     */
    public static @NonNull StoredBalance from(@NonNull StockBalance balance) {
        return new StoredBalance(balance.getId(), balance.getLocationId(), balance.getProductId(),
                balance.getOnHand(), balance.getReserved());
    }
}
