package com.crateo.inventory.core.dto.request.location;

import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;

import com.crateo.inventory.core.enums.LocationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /locations}.
 *
 * @param name the name, unique in the business ignoring case and accents; stored trimmed, with single spaces
 * @param type a warehouse or a branch
 */
public record LocationReq(
        @NotBlank @Size(max = MAX_LOCATION_NAME_LENGTH) String name,
        @NotNull LocationType type
) {
}
