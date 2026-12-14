package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code PATCH /products/{productId}/units/{unitId}}: the unit's new name and selling price. Its quantity
 * never changes.
 *
 * @param version   the product version the caller last read; a change on top of a newer one is refused
 * @param name      the unit's name, unique in the product ignoring case and accents; stored trimmed, with single
 *                  spaces
 * @param sellPrice the selling price of one, in kobo, or {@code null} to clear it
 */
public record UnitUpdateReq(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String name,
        @Nullable @PositiveOrZero Long sellPrice
) {
}
