package com.crateo.customer.core.model;

import static com.crateo.customer.core.constant.SupplierConstants.FIELD_DETAILS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A supplier a user adds to their business.
 *
 * @param businessId the business, from the caller's token
 * @param createdBy  the user adding it
 * @param details    the supplier's details
 */
public record NewSupplier(
        @NotNull UUID businessId,
        @NotNull UUID createdBy,
        @NotNull @Valid SupplierDetails details
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null
     */
    public NewSupplier {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(details, FIELD_DETAILS);
    }
}
