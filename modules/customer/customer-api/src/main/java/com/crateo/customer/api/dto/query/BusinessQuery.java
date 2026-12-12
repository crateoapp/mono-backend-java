package com.crateo.customer.api.dto.query;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Asks for a business's details.
 *
 * @param businessId the business
 */
public record BusinessQuery(@NotNull UUID businessId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} is null
     */
    public BusinessQuery {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
    }
}
