package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.constant.category.CategoryConstants.FIELD_CATEGORY_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A deactivation or reactivation of a category, on top of the version the user last read.
 *
 * @param categoryId the category
 * @param version    the version the caller last read
 * @param updatedBy  the user making the change
 * @param active     whether new products may be put in it from now on
 */
public record CategoryStatusChange(
        @NotNull UUID categoryId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy,
        boolean active
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code categoryId} or {@code updatedBy} is
     *                         null, or {@code version} is negative
     */
    public CategoryStatusChange {
        Guards.requireNonNull(categoryId, FIELD_CATEGORY_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
    }
}
