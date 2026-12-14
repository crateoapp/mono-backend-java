package com.crateo.inventory.core.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Body of {@code PATCH /locations/{locationId}/status}.
 *
 * @param version the version the caller last read; a change on top of a newer one is refused
 * @param active  {@code false} to deactivate the location, {@code true} to reactivate it
 */
public record LocationStatusReq(
        @NotNull @PositiveOrZero Long version,
        @NotNull Boolean active
) {
}
