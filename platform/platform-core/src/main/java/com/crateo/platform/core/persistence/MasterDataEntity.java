package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ACTIVE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;

import com.crateo.platform.contracts.Guards;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

/**
 * A tenant row that people create and edit: who created and last changed it and when, an optimistic-lock
 * {@code version}, and an {@code active} flag. It is created active.
 */
@MappedSuperclass
@NullUnmarked
public abstract class MasterDataEntity extends TenantEntity {

    @Column(name = COLUMN_ACTIVE, nullable = false)
    private boolean active;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private Instant updatedAt;

    @Column(name = COLUMN_UPDATED_BY)
    private @Nullable UUID updatedBy;

    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private long version;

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
        super(id, businessId);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Records who changed the row and when; the version moves on when the change is flushed.
     *
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when either
     *                                                             is null
     */
    public void touch(@NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.updatedBy = updatedBy;
        this.updatedAt = now;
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

    /**
     * Returns the user who created the row.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the row was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the row was last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Returns the user who last changed the row, {@code null} until then.
     *
     * @return the {@code updatedBy}
     */
    public @Nullable UUID getUpdatedBy() {
        return updatedBy;
    }

    /**
     * Returns the optimistic-lock version.
     *
     * @return the {@code version}
     */
    public long getVersion() {
        return version;
    }
}
