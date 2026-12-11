package com.crateo.customer.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code CustomerApi.createBusiness}.
 *
 * @param businessId the created business's ID
 */
public record CreateBusinessResult(@NotNull UUID businessId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} is null
     */
    public CreateBusinessResult {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
    }
}
