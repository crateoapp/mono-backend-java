package com.crateo.inventory.core.dto.response.category;

import com.crateo.inventory.core.model.category.StoredCategory;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A category in the bodies of the {@code /categories} routes. The users are AuthModule user IDs.
 *
 * @param id        the category
 * @param name      its name
 * @param active    whether new products may be put in it
 * @param version   the version the next change must name
 * @param createdAt when it was created
 * @param createdBy the user who created it
 * @param updatedAt when it was last changed
 * @param updatedBy the user who last changed it, {@code null} until then
 */
public record CategoryRes(
        @NonNull UUID id,
        @NonNull String name,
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
     * @param stored the stored category
     * @return the response
     */
    public static @NonNull CategoryRes from(@NonNull StoredCategory stored) {
        return new CategoryRes(stored.id(), stored.name(), stored.active(), stored.version(), stored.createdAt(),
                stored.createdBy(), stored.updatedAt(), stored.updatedBy());
    }
}
