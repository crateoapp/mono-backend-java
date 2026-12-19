package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.location.LocationConstants.COLUMN_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.FIELD_TYPE;
import static com.crateo.inventory.core.constant.location.LocationConstants.MAX_LOCATION_NAME_LENGTH;
import static com.crateo.inventory.core.constant.location.LocationConstants.TABLE_LOCATION;
import static com.crateo.platform.core.persistence.PersistenceConstants.ATTRIBUTE_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;

import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.NamedMasterDataEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * A business's warehouse or branch, mapped to {@code location}. The type is stored as the {@code LocationType} name.
 */
@Entity
@Table(name = TABLE_LOCATION)
@AttributeOverride(
        name = ATTRIBUTE_NAME,
        column = @Column(name = COLUMN_NAME, nullable = false, length = MAX_LOCATION_NAME_LENGTH)
)
public class Location extends NamedMasterDataEntity {

    @Column(name = COLUMN_TYPE, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String type;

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
        super(id, now, createdBy, businessId, name, MAX_LOCATION_NAME_LENGTH);
        Guards.requireNonNull(type, FIELD_TYPE);
        this.type = type.name();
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
        Guards.requireNonNull(type, FIELD_TYPE);
        changeName(name, MAX_LOCATION_NAME_LENGTH, updatedBy, now);
        this.type = type.name();
    }

    /**
     * Returns whether the location is a warehouse or a branch.
     *
     * @return the {@code type} as a {@code LocationType}
     */
    public LocationType getType() {
        return LocationType.valueOf(type);
    }
}
