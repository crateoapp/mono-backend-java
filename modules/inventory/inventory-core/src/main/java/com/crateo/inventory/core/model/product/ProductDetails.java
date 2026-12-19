package com.crateo.inventory.core.model.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_REORDER_POINT;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SKU;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_VAT_CLASS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * The fields of a product a user sets when creating or editing it.
 *
 * @param sku          the stock-keeping unit, unique in the business ignoring case and accents
 * @param name         the product's name
 * @param categoryId   the category, or {@code null} for none
 * @param barcode      the barcode, unique in the business, or {@code null} (or blank) for none
 * @param vatClass     how VAT applies to its sales
 * @param reorderPoint the stock level, in base units, at or below which it is low
 */
public record ProductDetails(
        @NotBlank @Size(max = MAX_SKU_LENGTH) String sku,
        @NotBlank @Size(max = MAX_PRODUCT_NAME_LENGTH) String name,
        @Nullable UUID categoryId,
        @Nullable @Size(max = MAX_BARCODE_LENGTH) String barcode,
        @NotNull VatClass vatClass,
        @Min(MIN_AMOUNT) long reorderPoint
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code sku} or {@code name} is blank or too
     *                         long, {@code barcode} is too long, {@code vatClass} is null, or {@code reorderPoint} is
     *                         negative
     */
    public ProductDetails {
        Guards.requireNotBlank(sku, FIELD_SKU);
        Guards.requireMaxLength(sku, MAX_SKU_LENGTH, FIELD_SKU);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_PRODUCT_NAME_LENGTH, FIELD_NAME);
        if (Objects.nonNull(barcode)) {
            Guards.requireMaxLength(barcode, MAX_BARCODE_LENGTH, FIELD_BARCODE);
        }
        Guards.requireNonNull(vatClass, FIELD_VAT_CLASS);
        Guards.requireAtLeast(reorderPoint, MIN_AMOUNT, FIELD_REORDER_POINT);
    }

    /**
     * Returns these details as stored: {@code sku} and {@code name} trimmed with each run of whitespace made one
     * space, and {@code barcode} without whitespace, or {@code null} when blank.
     *
     * @return the normalized details
     */
    public ProductDetails normalized() {
        String storedBarcode = StringUtils.isBlank(barcode) ? null : StringUtils.deleteWhitespace(barcode);
        return new ProductDetails(StringUtils.normalizeSpace(sku), StringUtils.normalizeSpace(name), categoryId,
                storedBarcode, vatClass, reorderPoint);
    }
}
