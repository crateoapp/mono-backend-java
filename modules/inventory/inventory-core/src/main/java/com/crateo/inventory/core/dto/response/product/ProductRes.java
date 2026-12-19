package com.crateo.inventory.core.dto.response.product;

import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.inventory.core.model.product.StoredProduct;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A product in the bodies of the {@code /products} routes. The cost is left out for users without {@code COST_VIEW};
 * the users are AuthModule user IDs.
 *
 * @param id           the product
 * @param sku          its stock-keeping unit
 * @param name         its name
 * @param categoryId   its category, or {@code null} for none
 * @param barcode      its barcode, or {@code null} for none
 * @param vatClass     how VAT applies to its sales
 * @param reorderPoint the stock level, in base units, at or below which it is low
 * @param currency     the ISO 4217 code of its cost and prices
 * @param avgCost      the weighted average cost of one base unit, in kobo, or {@code null} when hidden
 * @param active       whether it may be bought and sold
 * @param version      the version the next change must name
 * @param units        its units, the base unit first
 * @param createdAt    when it was created
 * @param createdBy    the user who created it
 * @param updatedAt    when it was last changed
 * @param updatedBy    the user who last changed it, {@code null} until then
 */
public record ProductRes(
        @NonNull UUID id,
        @NonNull String sku,
        @NonNull String name,
        @Nullable UUID categoryId,
        @Nullable String barcode,
        @NonNull VatClass vatClass,
        long reorderPoint,
        @NonNull String currency,
        @Nullable BigDecimal avgCost,
        boolean active,
        long version,
        @NonNull List<ProductUnitRes> units,
        @NonNull Instant createdAt,
        @NonNull UUID createdBy,
        @NonNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Returns the response for {@code stored}, with its cost only when {@code showCost}.
     *
     * @param stored   the stored product
     * @param showCost whether the user may see costs
     * @return the response
     */
    public static @NonNull ProductRes from(@NonNull StoredProduct stored, boolean showCost) {
        List<ProductUnitRes> units = stored.units().stream().map(ProductUnitRes::from).toList();
        return new ProductRes(stored.id(), stored.sku(), stored.name(), stored.categoryId(), stored.barcode(),
                stored.vatClass(), stored.reorderPoint(), stored.currency(), showCost ? stored.avgCost() : null,
                stored.active(), stored.version(), units, stored.createdAt(), stored.createdBy(), stored.updatedAt(),
                stored.updatedBy());
    }
}
