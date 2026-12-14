package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.constant.category.CategoryConstants.FIELD_CATEGORY_ID;
import static com.crateo.inventory.core.constant.category.CategoryConstants.MAX_CATEGORY_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * A rename of a category, on top of the version the user last read.
 *
 * @param categoryId the category
 * @param version    the version the caller last read
 * @param updatedBy  the user making the change
 * @param name       the new name as sent; stored trimmed, with single spaces
 */
public record CategoryEdit(
        @NotNull UUID categoryId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        @NotBlank @Size(max = MAX_CATEGORY_NAME_LENGTH) String name
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any object component is null,
     *                         {@code name} is blank, or {@code version} is negative
     */
    public CategoryEdit {
        Guards.requireNonNull(categoryId, FIELD_CATEGORY_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNotBlank(name, FIELD_NAME);
    }
}
