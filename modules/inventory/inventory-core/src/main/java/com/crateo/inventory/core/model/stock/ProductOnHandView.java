package com.crateo.inventory.core.model.stock;

import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A product's on-hand summed over every location, as {@code StockBalanceRepo} reads it.
 */
public interface ProductOnHandView {

    /**
     * Returns the product.
     *
     * @return the ID
     */
    @NonNull UUID getProductId();

    /**
     * Returns the product's on-hand over all locations, in base units.
     *
     * @return the total
     */
    long getOnHand();
}
