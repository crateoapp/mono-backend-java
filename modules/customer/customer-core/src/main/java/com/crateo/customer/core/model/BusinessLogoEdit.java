package com.crateo.customer.core.model;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_VERSION;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * An upload or removal of a business's logo by its owner, on top of the version they last read.
 *
 * @param businessId the business, from the caller's token
 * @param version    the settings version the caller last read
 * @param updatedBy  the user making the change
 */
public record BusinessLogoEdit(
        @NotNull UUID businessId,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull UUID updatedBy
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} or {@code updatedBy} is
     *                         null, or {@code version} is negative
     */
    public BusinessLogoEdit {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireAtLeast(version, MIN_AGGREGATE_VERSION, FIELD_VERSION);
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
    }
}
