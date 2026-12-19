package com.crateo.customer.core.model;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.customer.core.entity.Supplier;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A supplier as stored, with the version a change must name and who created and last changed it.
 *
 * @param id        the supplier
 * @param name      its name
 * @param phone     its phone number, or {@code null}
 * @param email     its email address, or {@code null}
 * @param address   its address, or {@code null}
 * @param tin       its tax identification number, or {@code null}
 * @param notes     the notes about it, or {@code null}
 * @param active    whether new documents may name it
 * @param version   the version a change must name
 * @param createdAt when it was created
 * @param createdBy the user who created it
 * @param updatedAt when it was last changed
 * @param updatedBy the user who last changed it, {@code null} until then
 */
public record StoredSupplier(
        @NotNull UUID id,
        @NotBlank String name,
        @Nullable String phone,
        @Nullable String email,
        @Nullable String address,
        @Nullable String tin,
        @Nullable String notes,
        boolean active,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull Instant createdAt,
        @NotNull UUID createdBy,
        @NotNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Reads {@code supplier} as stored.
     *
     * @param supplier the supplier
     * @return its stored state
     */
    public static @NonNull StoredSupplier from(@NotNull Supplier supplier) {
        return new StoredSupplier(supplier.getId(), supplier.getName(), supplier.getPhone(), supplier.getEmail(),
                supplier.getAddress(), supplier.getTin(), supplier.getNotes(), supplier.isActive(),
                supplier.getVersion(), supplier.getCreatedAt(), supplier.getCreatedBy(), supplier.getUpdatedAt(),
                supplier.getUpdatedBy());
    }
}
