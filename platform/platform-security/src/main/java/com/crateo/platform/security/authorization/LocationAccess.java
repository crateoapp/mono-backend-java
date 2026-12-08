package com.crateo.platform.security.authorization;

import static com.crateo.platform.security.SecurityConstants.FIELD_LOCATION_IDS;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.util.CollectionUtils;

/**
 * Where the signed-in user may use a permission, for filtering lists: every location of the business (no location
 * filter), or only {@code locationIds} (a {@code location_id IN (...)} filter; none at all when empty).
 *
 * @param allLocations whether every location of the business is allowed; {@code locationIds} is then empty
 * @param locationIds  the allowed locations when not {@code allLocations}
 */
public record LocationAccess(boolean allLocations, @NotNull Set<UUID> locationIds) {

    private static final LocationAccess ALL = new LocationAccess(true, Set.of());

    /**
     * Keeps an unmodifiable copy of {@code locationIds}.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code locationIds} is null
     */
    public LocationAccess {
        Guards.requireNonNull(locationIds, FIELD_LOCATION_IDS);
        locationIds = Set.copyOf(locationIds);
    }

    /**
     * Returns access to every location of the business.
     *
     * @return the access
     */
    public static LocationAccess all() {
        return ALL;
    }

    /**
     * Returns access to {@code locationIds} only.
     *
     * @param locationIds the allowed locations; empty allows none
     * @return the access
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code locationIds} is null
     */
    public static LocationAccess only(@NotNull Set<UUID> locationIds) {
        return new LocationAccess(false, locationIds);
    }

    /**
     * Tells whether {@code locationId} is allowed.
     *
     * @param locationId the location; null is never allowed
     * @return {@code true} when {@code allLocations}, or {@code locationIds} holds {@code locationId}
     */
    public boolean allows(@Nullable UUID locationId) {
        return Objects.nonNull(locationId) && (allLocations || locationIds.contains(locationId));
    }

    /**
     * Tells whether no location at all is allowed, so a list query can return nothing without asking the database.
     *
     * @return {@code true} when not {@code allLocations} and {@code locationIds} is empty
     */
    public boolean none() {
        return !allLocations && CollectionUtils.isEmpty(locationIds);
    }
}
