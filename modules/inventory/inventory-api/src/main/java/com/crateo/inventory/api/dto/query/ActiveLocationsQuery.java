package com.crateo.inventory.api.dto.query;

import static com.crateo.inventory.api.InventoryApiConstants.MAX_LOCATION_IDS;
import static com.crateo.inventory.api.InventoryApiConstants.MIN_LOCATION_IDS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_IDS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Asks which of {@code locationIds} are active locations of {@code businessId}, e.g. before giving someone a role
 * there. Capped at {@code MAX_LOCATION_IDS} instead of paged, since it looks IDs up rather than listing.
 *
 * @param businessId  the business the locations must belong to
 * @param locationIds the IDs to check, at least one; kept as an unmodifiable copy
 */
public record ActiveLocationsQuery(
        @NotNull UUID businessId,
        @NotEmpty @Size(max = MAX_LOCATION_IDS) Set<@NotNull UUID> locationIds
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code locationIds}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when a component is null, or
     *                              {@code locationIds} is empty or holds more than {@code MAX_LOCATION_IDS}
     * @throws NullPointerException when {@code locationIds} holds a null ID
     */
    public ActiveLocationsQuery {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(locationIds, FIELD_LOCATION_IDS);
        Guards.requireBetween(locationIds.size(), MIN_LOCATION_IDS, MAX_LOCATION_IDS, FIELD_LOCATION_IDS);
        locationIds = Set.copyOf(locationIds);
    }
}
