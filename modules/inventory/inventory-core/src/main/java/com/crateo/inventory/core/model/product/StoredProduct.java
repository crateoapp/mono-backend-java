package com.crateo.inventory.core.model.product;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.inventory.core.entity.Product;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A product as stored, with its units, the version a change must name, and who created and last changed it.
 *
 * @param id           the product
 * @param sku          its stock-keeping unit
 * @param name         its name
 * @param categoryId   its category, or {@code null} for none
 * @param barcode      its barcode, or {@code null} for none
 * @param vatClass     how VAT applies to its sales
 * @param reorderPoint the stock level, in base units, at or below which it is low
 * @param currency     the ISO 4217 code of its cost and prices
 * @param avgCost      the weighted average cost of one base unit, in kobo
 * @param active       whether it may be bought and sold
 * @param version      the version a change must name
 * @param units        its units, smallest first, so the base unit leads
 * @param createdAt    when it was created
 * @param createdBy    the user who created it
 * @param updatedAt    when it was last changed
 * @param updatedBy    the user who last changed it, {@code null} until then
 */
public record StoredProduct(
        @NotNull UUID id,
        @NotBlank String sku,
        @NotBlank String name,
        @Nullable UUID categoryId,
        @Nullable String barcode,
        @NotNull VatClass vatClass,
        long reorderPoint,
        @NotBlank String currency,
        @NotNull BigDecimal avgCost,
        boolean active,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull List<@NotNull @Valid StoredUnit> units,
        @NotNull Instant createdAt,
        @NotNull UUID createdBy,
        @NotNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Makes {@code units} an immutable copy.
     */
    public StoredProduct {
        units = List.copyOf(units);
    }

    /**
     * Reads {@code product} and its units as stored, the units ordered by quantity. O(u log u) in its units; call it
     * only on a product whose units are already loaded.
     *
     * @param product the product
     * @return its stored state
     */
    public static @NonNull StoredProduct from(@NotNull Product product) {
        List<StoredUnit> units = product.getUnits().stream()
                .map(StoredUnit::from)
                .sorted(Comparator.comparingLong(StoredUnit::baseQty))
                .toList();
        return new StoredProduct(product.getId(), product.getSku(), product.getName(), product.getCategoryId(),
                product.getBarcode(), product.getVatClass(), product.getReorderPoint(), product.getCurrency(),
                product.getAvgCost(), product.isActive(), product.getVersion(), units, product.getCreatedAt(),
                product.getCreatedBy(), product.getUpdatedAt(), product.getUpdatedBy());
    }
}
