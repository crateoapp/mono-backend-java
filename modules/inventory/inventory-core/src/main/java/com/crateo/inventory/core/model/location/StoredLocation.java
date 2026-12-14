package com.crateo.inventory.core.model.location;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A location as stored, with the version a change must name and who created and last changed it.
 *
 * @param id        the location
 * @param name      its name
 * @param type      a warehouse or a branch
 * @param active    whether it is in use
 * @param version   the version a change must name
 * @param createdAt when it was created
 * @param createdBy the user who created it
 * @param updatedAt when it was last changed
 * @param updatedBy the user who last changed it, {@code null} until then
 */
public record StoredLocation(
        @NotNull UUID id,
        @NotBlank String name,
        @NotNull LocationType type,
        boolean active,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull Instant createdAt,
        @NotNull UUID createdBy,
        @NotNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Reads {@code location} as stored.
     *
     * @param location the location
     * @return its stored state
     */
    public static @NonNull StoredLocation from(@NotNull Location location) {
        return new StoredLocation(location.getId(), location.getName(), location.getType(), location.isActive(),
                location.getVersion(), location.getCreatedAt(), location.getCreatedBy(), location.getUpdatedAt(),
                location.getUpdatedBy());
    }
}
