package com.crateo.inventory.core.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Body of the {@code PATCH .../{id}/status} routes of locations, categories, products and product units.
 *
 * @param version the version the caller last read; a change on top of a newer one is refused
 * @param active  {@code false} to deactivate, {@code true} to reactivate
 */
public record StatusReq(
        @NotNull @PositiveOrZero Long version,
        @NotNull Boolean active
) {
}
