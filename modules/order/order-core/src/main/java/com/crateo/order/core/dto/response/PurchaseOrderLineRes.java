package com.crateo.order.core.dto.response;

import com.crateo.order.core.model.StoredPurchaseOrderLine;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * A purchase order line in the bodies of the {@code /purchase-orders} routes. Amounts are in kobo.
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
 * @param netMinor      quantity times unit cost
 * @param vatMinor      the VAT on the net amount
 */
public record PurchaseOrderLineRes(
        @NonNull UUID id,
        int lineNo,
        @NonNull UUID productId,
        @NonNull UUID unitId,
        @NonNull String sku,
        @NonNull String productName,
        @NonNull String unitName,
        long unitBaseQty,
        long quantity,
        long baseQuantity,
        long unitCostMinor,
        @NonNull VatClass vatClass,
        long netMinor,
        long vatMinor
) {

    /**
     * Returns the response for {@code stored}.
     *
     * @param stored the stored line
     * @return the response
     */
    public static @NonNull PurchaseOrderLineRes from(@NonNull StoredPurchaseOrderLine stored) {
        return new PurchaseOrderLineRes(stored.id(), stored.lineNo(), stored.productId(), stored.unitId(),
                stored.sku(), stored.productName(), stored.unitName(), stored.unitBaseQty(), stored.quantity(),
                stored.baseQuantity(), stored.unitCostMinor(), stored.vatClass(), stored.netMinor(),
                stored.vatMinor());
    }
}
