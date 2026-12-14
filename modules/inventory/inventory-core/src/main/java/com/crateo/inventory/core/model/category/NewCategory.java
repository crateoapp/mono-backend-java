package com.crateo.inventory.core.model.category;

import static com.crateo.inventory.core.constant.category.CategoryConstants.MAX_CATEGORY_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * A category a user adds to their business.
 *
 * @param businessId the business, the tenant
 * @param createdBy  the user adding it
 * @param name       the name as sent; stored trimmed, with single spaces
 */
public record NewCategory(
        @NotNull UUID businessId,
        @NotNull UUID createdBy,
        @NotBlank @Size(max = MAX_CATEGORY_NAME_LENGTH) String name
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null or {@code name} is
     *                         blank
     */
    public NewCategory {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNotBlank(name, FIELD_NAME);
    }
}
