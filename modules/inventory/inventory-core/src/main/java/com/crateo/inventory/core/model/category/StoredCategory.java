package com.crateo.inventory.core.model.category;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.inventory.core.entity.Category;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A category as stored, with the version a change must name and who created and last changed it.
 *
 * @param id        the category
 * @param name      its name
 * @param active    whether new products may be put in it
 * @param version   the version a change must name
 * @param createdAt when it was created
 * @param createdBy the user who created it
 * @param updatedAt when it was last changed
 * @param updatedBy the user who last changed it, {@code null} until then
 */
public record StoredCategory(
        @NotNull UUID id,
        @NotBlank String name,
        boolean active,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull Instant createdAt,
        @NotNull UUID createdBy,
        @NotNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Reads {@code category} as stored.
     *
     * @param category the category
     * @return its stored state
     */
    public static @NonNull StoredCategory from(@NotNull Category category) {
        return new StoredCategory(category.getId(), category.getName(), category.isActive(), category.getVersion(),
                category.getCreatedAt(), category.getCreatedBy(), category.getUpdatedAt(), category.getUpdatedBy());
    }
}
