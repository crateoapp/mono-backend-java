package com.crateo.inventory.core.dto.response.product;

import com.crateo.inventory.core.model.product.StoredUnit;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A unit of a product in {@code ProductRes}.
 *
 * @param id        the unit
 * @param name      its name
 * @param baseQty   base units in one of it; 1 for the base unit
 * @param sellPrice the selling price of one, in kobo of the product's currency, or {@code null} when not set
 * @param active    whether the product may still be bought and sold in it
 */
public record ProductUnitRes(
        @NonNull UUID id,
        @NonNull String name,
        long baseQty,
        @Nullable Long sellPrice,
        boolean active
) {

    /**
     * Returns the response for {@code stored}.
     *
     * @param stored the stored unit
     * @return the response
     */
    public static @NonNull ProductUnitRes from(@NonNull StoredUnit stored) {
        return new ProductUnitRes(stored.id(), stored.name(), stored.baseQty(), stored.sellPrice(), stored.active());
    }
}
