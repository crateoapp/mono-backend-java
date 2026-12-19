package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;

import com.crateo.platform.contracts.Guards;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NullUnmarked;

/**
 * A {@code MasterDataEntity} with a required {@code name}. The column length differs per table, so each entity
 * overrides it with {@code @AttributeOverride(name = "name", ...)} and passes the same limit to the constructor and
 * {@code changeName}.
 */
@MappedSuperclass
@NullUnmarked
public abstract class NamedMasterDataEntity extends MasterDataEntity {

    @Column(name = COLUMN_NAME, nullable = false)
    private String name;

    /**
     * Required by JPA.
     */
    protected NamedMasterDataEntity() {
    }

    /**
     * Sets the key, tenant, creation stamp and name of a new, active row.
     *
     * @param id            the primary key (UUIDv7)
     * @param now           the creation time
     * @param createdBy     the user creating it
     * @param businessId    the business, the tenant
     * @param name          the name, already normalized
     * @param maxNameLength the length of the name column
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or longer
     *                                                             than {@code maxNameLength}
     */
    protected NamedMasterDataEntity(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotBlank String name,
            @Positive int maxNameLength
    ) {
        super(id, now, createdBy, businessId);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, maxNameLength, FIELD_NAME);
        this.name = name;
    }

    /**
     * Sets the name and records who changed the row and when; the version moves on when the change is flushed.
     *
     * @param name          the new name, already normalized
     * @param maxNameLength the length of the name column
     * @param updatedBy     the user making the change
     * @param now           the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or longer
     *                                                             than {@code maxNameLength}
     */
    protected void changeName(
            @NotBlank String name,
            @Positive int maxNameLength,
            @NotNull UUID updatedBy,
            @NotNull Instant now
    ) {
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, maxNameLength, FIELD_NAME);
        touch(updatedBy, now);
        this.name = name;
    }

    /**
     * Returns the row's name.
     *
     * @return the {@code name}
     */
    public String getName() {
        return name;
    }
}
