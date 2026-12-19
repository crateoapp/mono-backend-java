package com.crateo.order.core.model;

import com.crateo.order.core.entity.PurchaseOrderLine;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A purchase order line as stored.
 *
 * @param id            the line
 * @param lineNo        its position on the order, from 1
 * @param productId     the product
 * @param unitId        the unit the quantity is counted in
 * @param sku           the product's SKU when the order was saved
 * @param productName   the product's name when the order was saved
 * @param unitName      the unit's name when the order was saved
 * @param unitBaseQty   base units in one of the unit when the order was saved
 * @param quantity      how many of the unit are ordered
 * @param baseQuantity  the quantity in base units
 * @param unitCostMinor kobo per unit, VAT excluded
 * @param vatClass      how VAT applies to the line
 * @param netMinor      quantity times unit cost, in kobo
 * @param vatMinor      the VAT on the net amount, in kobo
 */
public record StoredPurchaseOrderLine(
        @NotNull UUID id,
        int lineNo,
        @NotNull UUID productId,
        @NotNull UUID unitId,
        @NotBlank String sku,
        @NotBlank String productName,
        @NotBlank String unitName,
        long unitBaseQty,
        long quantity,
        long baseQuantity,
        long unitCostMinor,
        @NotNull VatClass vatClass,
        long netMinor,
        long vatMinor
) {

    /**
     * Reads {@code line} as stored.
     *
     * @param line the line
     * @return its stored state
     */
    public static @NonNull StoredPurchaseOrderLine from(@NotNull PurchaseOrderLine line) {
        return new StoredPurchaseOrderLine(line.getId(), line.getLineNo(), line.getProductId(), line.getUnitId(),
                line.getSku(), line.getProductName(), line.getUnitName(), line.getUnitBaseQty(), line.getQuantity(),
                line.getBaseQuantity(), line.getUnitCostMinor(), line.getVatClass(), line.getNetMinor(),
                line.getVatMinor());
    }
}
