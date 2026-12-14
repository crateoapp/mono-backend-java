package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.location.LocationConstants.COLUMN_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;
import static com.crateo.inventory.core.constant.location.LocationConstants.TABLE_LOCATION;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ACTIVE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business's warehouse or branch, mapped to {@code location}. The type is stored as the {@code LocationType} name.
 */
@Entity
@Table(name = TABLE_LOCATION)
public class Location extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_NAME, nullable = false, length = MAX_LOCATION_NAME_LENGTH)
    private String name;

    @Column(name = COLUMN_TYPE, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String type;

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
    protected Location() {
    }

    /**
     * Creates an active location.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the creation time
     * @param createdBy  the user creating it
     * @param businessId the business, the tenant
     * @param type       a warehouse or a branch
     * @param name       the name, already normalized
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or
     *                                                             longer than {@code MAX_LOCATION_NAME_LENGTH}
     */
    public Location(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotNull LocationType type,
            @NotBlank @Size(max = MAX_LOCATION_NAME_LENGTH) String name
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(type, FIELD_TYPE);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_LOCATION_NAME_LENGTH, FIELD_NAME);
        this.id = id;
        this.businessId = businessId;
        this.name = name;
        this.type = type.name();
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Renames the location and sets its type; the version moves on when the change is flushed.
     *
     * @param name      the new name, already normalized
     * @param type      a warehouse or a branch
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or
     *                                                             longer than {@code MAX_LOCATION_NAME_LENGTH}
     */
    public void changeDetails(
            @NotBlank @Size(max = MAX_LOCATION_NAME_LENGTH) String name,
            @NotNull LocationType type,
            @NotNull UUID updatedBy,
            @NotNull Instant now
    ) {
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_LOCATION_NAME_LENGTH, FIELD_NAME);
        Guards.requireNonNull(type, FIELD_TYPE);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.name = name;
        this.type = type.name();
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    /**
     * Deactivates or reactivates the location; the version moves on when the change is flushed.
     *
     * @param active    whether the location is in use from now on
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code updatedBy} or {@code now} is null
     */
    public void changeActive(boolean active, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.active = active;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the business, the tenant.
     *
     * @return the {@code businessId}
     */
    public UUID getBusinessId() {
        return businessId;
    }

    /**
     * Returns the location's name.
     *
     * @return the {@code name}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns whether the location is a warehouse or a branch.
     *
     * @return the {@code type} as a {@code LocationType}
     */
    public LocationType getType() {
        return LocationType.valueOf(type);
    }

    /**
     * Returns whether the location is in use.
     *
     * @return {@code active}
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the user who created the location.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the location was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the location was last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Returns the user who last changed the location, {@code null} until then.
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
