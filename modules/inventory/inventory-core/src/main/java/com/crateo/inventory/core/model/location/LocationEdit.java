package com.crateo.inventory.core.model.location;

import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * A rename or type change of a location by its owner, on top of the version they last read.
 *
 * @param locationId the location
 * @param version    the version the caller last read
 * @param updatedBy  the user making the change
 * @param name       the new name as sent; stored trimmed, with single spaces
 * @param type       a warehouse or a branch
 */
public record LocationEdit(
        @NotNull UUID locationId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotBlank @Size(max = MAX_LOCATION_NAME_LENGTH) String name,
        @NotNull LocationType type
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any object component is null,
     *                         {@code name} is blank, or {@code version} is negative
     */
    public LocationEdit {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireNonNull(type, FIELD_TYPE);
    }
}
