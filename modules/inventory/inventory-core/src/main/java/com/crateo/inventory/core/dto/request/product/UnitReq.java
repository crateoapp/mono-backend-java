package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_PACK_QTY;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /products/{productId}/units}: a pack unit added to an existing product, e.g. a carton of 24.
 *
 * @param version   the product version the caller last read; a change on top of a newer one is refused
 * @param name      the unit's name, unique in the product ignoring case and accents; stored trimmed, with single
 *                  spaces
 * @param baseQty   whole base units in one, at least 2; never changes once created
 * @param sellPrice the selling price of one, in kobo, or {@code null} when not sold in it
 */
public record UnitReq(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String name,
        @NotNull @Min(MIN_PACK_QTY) Long baseQty,
        @Nullable @PositiveOrZero Long sellPrice
) {
}
