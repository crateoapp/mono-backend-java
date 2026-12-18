package com.crateo.inventory.core.dto.response.stock;

import com.crateo.inventory.core.model.stock.StoredBalance;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A product's stock at a location, in base units, in the bodies of {@code GET /stock/balances}.
 *
 * @param productId  the product
 * @param locationId the location
 * @param onHand     the quantity held
 * @param reserved   the part held for open orders
 * @param available  the part that can still be sold: {@code onHand} less {@code reserved}
 */
public record BalanceRes(
        @NonNull UUID productId,
        @NonNull UUID locationId,
        long onHand,
        long reserved,
        long available
) {

    /**
     * Returns the response for {@code stored}.
     *
     * @param stored the stored balance
     * @return the response
     */
    public static @NonNull BalanceRes from(@NonNull StoredBalance stored) {
        return new BalanceRes(stored.productId(), stored.locationId(), stored.onHand(), stored.reserved(),
                stored.onHand() - stored.reserved());
    }
}
