package com.crateo.inventory.core.dto.response.location;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.inventory.core.model.location.StoredLocation;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A location in the bodies of the {@code /locations} routes. The users are AuthModule user IDs; the client resolves
 * their names from the member list.
 *
 * @param id        the location
 * @param name      its name
 * @param type      a warehouse or a branch
 * @param active    whether it is in use
 * @param version   the version the next change must name
 * @param createdAt when it was created
 * @param createdBy the user who created it
 * @param updatedAt when it was last changed
 * @param updatedBy the user who last changed it, {@code null} until then
 */
public record LocationRes(
        @NonNull UUID id,
        @NonNull String name,
        @NonNull LocationType type,
        boolean active,
        long version,
        @NonNull Instant createdAt,
        @NonNull UUID createdBy,
        @NonNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Returns the response for {@code stored}.
     *
     * @param stored the stored location
     * @return the response
     */
    public static @NonNull LocationRes from(@NonNull StoredLocation stored) {
        return new LocationRes(stored.id(), stored.name(), stored.type(), stored.active(), stored.version(),
                stored.createdAt(), stored.createdBy(), stored.updatedAt(), stored.updatedBy());
    }
}
