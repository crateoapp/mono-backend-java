package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;

import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code PATCH /products/{productId}}: the product's details replace the stored ones; units are not changed
 * here.
 *
 * @param version      the version the caller last read; a change on top of a newer one is refused
 * @param sku          the stock-keeping unit, unique in the business ignoring case and accents
 * @param name         the product's name
 * @param categoryId   the category, or {@code null} for none; a new one must be active
 * @param barcode      the barcode, unique in the business; {@code null} or blank for none
 * @param vatClass     how VAT applies to its sales
 * @param reorderPoint the stock level, in base units, at or below which it is low
 * @param costPrice    the new cost of one base unit, in kobo, or {@code null} to keep it. Needs {@code COST_VIEW}
 */
public record ProductUpdateReq(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = MAX_SKU_LENGTH) String sku,
        @NotBlank @Size(max = MAX_PRODUCT_NAME_LENGTH) String name,
        @Nullable UUID categoryId,
        @Nullable @Size(max = MAX_BARCODE_LENGTH) String barcode,
        @NotNull VatClass vatClass,
        @NotNull @PositiveOrZero Long reorderPoint,
        @Nullable @PositiveOrZero Long costPrice
) {
}
