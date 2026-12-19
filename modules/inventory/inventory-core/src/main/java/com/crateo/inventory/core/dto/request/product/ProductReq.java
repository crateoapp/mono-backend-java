package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PACK_UNITS;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;

import com.crateo.platform.contracts.tax.VatClass;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /products}.
 *
 * @param sku          the stock-keeping unit, unique in the business ignoring case and accents; stored trimmed, with
 *                     single spaces
 * @param name         the product's name; stored trimmed, with single spaces
 * @param categoryId   an active category of the business, or {@code null} for none
 * @param barcode      the barcode, unique in the business; stored without whitespace; {@code null} or blank for none
 * @param vatClass     how VAT applies to its sales
 * @param reorderPoint the stock level, in base units, at or below which it is low; {@code null} for 0
 * @param costPrice    the cost of one base unit, in kobo; {@code null} for 0. Needs {@code COST_VIEW}
 * @param baseUnit     the unit stock is counted in
 * @param packUnits    up to {@code MAX_PACK_UNITS} units holding a whole number of base units; {@code null} for none
 */
public record ProductReq(
        @NotBlank @Size(max = MAX_SKU_LENGTH) String sku,
        @NotBlank @Size(max = MAX_PRODUCT_NAME_LENGTH) String name,
        @Nullable UUID categoryId,
        @Nullable @Size(max = MAX_BARCODE_LENGTH) String barcode,
        @NotNull VatClass vatClass,
        @Nullable @PositiveOrZero Long reorderPoint,
        @Nullable @PositiveOrZero Long costPrice,
        @NotNull @Valid BaseUnitReq baseUnit,
        @Nullable @Size(max = MAX_PACK_UNITS) List<@NotNull @Valid PackUnitReq> packUnits
) {
}
