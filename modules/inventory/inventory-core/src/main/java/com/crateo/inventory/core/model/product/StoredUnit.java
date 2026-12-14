package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;

import com.crateo.inventory.core.entity.ProductUnit;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A product's unit as stored.
 *
 * @param id        the unit
 * @param name      its name
 * @param baseQty   base units in one of it; 1 for the base unit
 * @param sellPrice the selling price of one, in kobo, or {@code null} when not set
 * @param active    whether the product may still be bought and sold in it
 */
public record StoredUnit(
        @NotNull UUID id,
        @NotBlank String name,
        @Min(BASE_UNIT_QTY) long baseQty,
        @Nullable Long sellPrice,
        boolean active
) {

    /**
     * Reads {@code unit} as stored.
     *
     * @param unit the unit
     * @return its stored state
     */
    public static @NonNull StoredUnit from(@NotNull ProductUnit unit) {
        return new StoredUnit(unit.getId(), unit.getName(), unit.getBaseQty(), unit.getSellPrice(), unit.isActive());
    }
}
