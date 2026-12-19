package com.crateo.order.core.model;

import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PRODUCT_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_SKU;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_BASE_QTY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_UNIT_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_VAT_CLASS;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_SKU_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MIN_UNIT_BASE_QTY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A requested line once InventoryModule has confirmed its product and unit: what is stored with the line, so the
 * order reads the same later whatever happens to the product.
 *
 * @param line        what the user asked for
 * @param sku         the product's SKU
 * @param productName the product's name
 * @param unitName    the unit's name
 * @param unitBaseQty base units in one of the unit
 * @param vatClass    how VAT applies to the line: the user's choice, else the product's own
 */
public record ResolvedLine(
        @NotNull @Valid PurchaseOrderLineInput line,
        @NotBlank @Size(max = MAX_SKU_LENGTH) String sku,
        @NotBlank @Size(max = MAX_PRODUCT_NAME_LENGTH) String productName,
        @NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String unitName,
        @Min(MIN_UNIT_BASE_QTY) long unitBaseQty,
        @NotNull VatClass vatClass
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, blank or too long, or
     *                         {@code unitBaseQty} is below {@code MIN_UNIT_BASE_QTY}
     */
    public ResolvedLine {
        Guards.requireNonNull(line, FIELD_LINE);
        Guards.requireNotBlank(sku, FIELD_SKU);
        Guards.requireMaxLength(sku, MAX_SKU_LENGTH, FIELD_SKU);
        Guards.requireNotBlank(productName, FIELD_PRODUCT_NAME);
        Guards.requireMaxLength(productName, MAX_PRODUCT_NAME_LENGTH, FIELD_PRODUCT_NAME);
        Guards.requireNotBlank(unitName, FIELD_UNIT_NAME);
        Guards.requireMaxLength(unitName, MAX_UNIT_NAME_LENGTH, FIELD_UNIT_NAME);
        Guards.requireAtLeast(unitBaseQty, MIN_UNIT_BASE_QTY, FIELD_UNIT_BASE_QTY);
        Guards.requireNonNull(vatClass, FIELD_VAT_CLASS);
    }
}
