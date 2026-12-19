package com.crateo.customer.core.dto.response;

import com.crateo.customer.core.model.StoredSupplier;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A supplier in the bodies of the {@code /suppliers} routes. The users are AuthModule user IDs; the client resolves
 * their names from the member list.
 *
 * @param id        the supplier
 * @param name      its name
 * @param phone     its phone number, or {@code null}
 * @param email     its email address, or {@code null}
 * @param address   its address, or {@code null}
 * @param tin       its tax identification number, or {@code null}
 * @param notes     the notes about it, or {@code null}
 * @param active    whether new documents may name it
 * @param version   the version the next change must name
 * @param createdAt when it was created
 * @param createdBy the user who created it
 * @param updatedAt when it was last changed
 * @param updatedBy the user who last changed it, {@code null} until then
 */
public record SupplierRes(
        @NonNull UUID id,
        @NonNull String name,
        @Nullable String phone,
        @Nullable String email,
        @Nullable String address,
        @Nullable String tin,
        @Nullable String notes,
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
     * @param stored the stored supplier
     * @return the response
     */
    public static @NonNull SupplierRes from(@NonNull StoredSupplier stored) {
        return new SupplierRes(stored.id(), stored.name(), stored.phone(), stored.email(), stored.address(),
                stored.tin(), stored.notes(), stored.active(), stored.version(), stored.createdAt(),
                stored.createdBy(), stored.updatedAt(), stored.updatedBy());
    }
}
