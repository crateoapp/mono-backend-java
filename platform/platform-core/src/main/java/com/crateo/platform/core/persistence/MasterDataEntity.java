package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ACTIVE;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NullUnmarked;

/**
 * An audited tenant row that people create, edit and switch on or off: an {@code active} flag on top of
 * {@code AuditedEntity}. It is created active.
 */
@MappedSuperclass
@NullUnmarked
public abstract class MasterDataEntity extends AuditedEntity {

    @Column(name = COLUMN_ACTIVE, nullable = false)
    private boolean active;

    /**
     * Required by JPA.
     */
    protected MasterDataEntity() {
    }

    /**
     * Sets the key, tenant and creation stamp of a new, active row.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the creation time
     * @param createdBy  the user creating it
     * @param businessId the business, the tenant
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    protected MasterDataEntity(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId
    ) {
        super(id, now, createdBy, businessId);
        this.active = true;
    }

    /**
     * Deactivates or reactivates the row; the version moves on when the change is flushed.
     *
     * @param active    whether the row is in use from now on
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code updatedBy} or {@code now} is null
     */
    public void changeActive(boolean active, @NotNull UUID updatedBy, @NotNull Instant now) {
        touch(updatedBy, now);
        this.active = active;
    }

    /**
     * Returns whether the row is in use.
     *
     * @return {@code active}
     */
    public boolean isActive() {
        return active;
    }
}
