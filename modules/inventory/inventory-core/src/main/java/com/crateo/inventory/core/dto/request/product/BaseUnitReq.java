package com.crateo.inventory.core.dto.request.product;

import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * The base unit in the body of {@code POST /products}: the unit stock is counted in.
 *
 * @param name      the unit's name, e.g. piece; stored trimmed, with single spaces
 * @param sellPrice the selling price of one, in kobo, or {@code null} when not sold singly
 */
public record BaseUnitReq(
        @NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String name,
        @Nullable @PositiveOrZero Long sellPrice
) {
}
