package com.crateo.inventory.core.dto.request.location;

import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;

import com.crateo.inventory.core.enums.LocationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PATCH /locations/{locationId}}.
 *
 * @param version the version the caller last read; a change on top of a newer one is refused
 * @param name    the new name, unique in the business ignoring case and accents; stored trimmed, with single spaces
 * @param type    a warehouse or a branch
 */
public record LocationUpdateReq(
        @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max = MAX_LOCATION_NAME_LENGTH) String name,
        @NotNull LocationType type
) {
}
