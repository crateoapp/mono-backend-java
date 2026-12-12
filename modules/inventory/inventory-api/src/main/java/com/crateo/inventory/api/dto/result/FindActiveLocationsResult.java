package com.crateo.inventory.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_IDS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.Set;
import java.util.UUID;

/**
 * The result of {@code InventoryQueryApi.findActiveLocations}: the asked-for IDs that are active locations of the
 * business. An ID left out is unknown, inactive or another business's; the result never says which.
 *
 * @param locationIds the matching IDs, possibly none; kept as an unmodifiable copy
 */
public record FindActiveLocationsResult(@NotNull Set<@NotNull UUID> locationIds) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code locationIds}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when {@code locationIds} is null
     * @throws NullPointerException when {@code locationIds} holds a null ID
     */
    public FindActiveLocationsResult {
        Guards.requireNonNull(locationIds, FIELD_LOCATION_IDS);
        locationIds = Set.copyOf(locationIds);
    }
}
