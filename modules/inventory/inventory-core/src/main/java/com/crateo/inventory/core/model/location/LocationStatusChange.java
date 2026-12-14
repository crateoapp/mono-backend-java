package com.crateo.inventory.core.model.location;

import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A deactivation or reactivation of a location by its owner, on top of the version they last read.
 *
 * @param locationId the location
 * @param version    the version the caller last read
 * @param updatedBy  the user making the change
 * @param active     whether the location is in use from now on
 */
public record LocationStatusChange(
        @NotNull UUID locationId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        boolean active
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code locationId} or {@code updatedBy} is
     *                         null, or {@code version} is negative
     */
    public LocationStatusChange {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
    }
}
