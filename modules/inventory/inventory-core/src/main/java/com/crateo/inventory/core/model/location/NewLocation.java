package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * A location an owner adds to their business.
 *
 * @param businessId the business, from the caller's token
 * @param createdBy  the user adding it
 * @param name       the name as sent; stored trimmed, with single spaces
 * @param type       a warehouse or a branch
 */
public record NewLocation(
        @NotNull UUID businessId,
        @NotNull UUID createdBy,
        @NotBlank @Size(max = MAX_LOCATION_NAME_LENGTH) String name,
        @NotNull LocationType type
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null, or {@code name} is
     *                         blank
     */
    public NewLocation {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireNonNull(type, FIELD_TYPE);
    }
}
