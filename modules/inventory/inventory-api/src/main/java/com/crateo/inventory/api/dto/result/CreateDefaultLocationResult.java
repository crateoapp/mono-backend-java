package com.crateo.inventory.api.dto.result;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_LOCATION_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code InventoryCommandApi.createDefaultLocation}.
 *
 * @param locationId the created location's ID
 */
public record CreateDefaultLocationResult(@NotNull UUID locationId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code locationId} is null
     */
    public CreateDefaultLocationResult {
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
    }
}
