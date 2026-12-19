package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.category.CategoryConstants.MAX_CATEGORY_NAME_LENGTH;
import static com.crateo.inventory.core.constant.category.CategoryConstants.TABLE_CATEGORY;
import static com.crateo.platform.core.persistence.PersistenceConstants.ATTRIBUTE_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;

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
 * A business's product category, mapped to {@code category}.
 */
@Entity
@Table(name = TABLE_CATEGORY)
@AttributeOverride(
        name = ATTRIBUTE_NAME,
        column = @Column(name = COLUMN_NAME, nullable = false, length = MAX_CATEGORY_NAME_LENGTH)
)
public class Category extends NamedMasterDataEntity {

    /**
     * Required by JPA.
     */
    protected Category() {
    }

    /**
     * Creates an active category.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the creation time
     * @param createdBy  the user creating it
     * @param businessId the business, the tenant
     * @param name       the name, already normalized
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or
     *                                                             longer than {@code MAX_CATEGORY_NAME_LENGTH}
     */
    public Category(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotBlank @Size(max = MAX_CATEGORY_NAME_LENGTH) String name
    ) {
        super(id, now, createdBy, businessId, name, MAX_CATEGORY_NAME_LENGTH);
    }

    /**
     * Renames the category; the version moves on when the change is flushed.
     *
     * @param name      the new name, already normalized
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null, or {@code name} is blank or
     *                                                             longer than {@code MAX_CATEGORY_NAME_LENGTH}
     */
    public void rename(
            @NotBlank @Size(max = MAX_CATEGORY_NAME_LENGTH) String name,
            @NotNull UUID updatedBy,
            @NotNull Instant now
    ) {
        changeName(name, MAX_CATEGORY_NAME_LENGTH, updatedBy, now);
    }
}
