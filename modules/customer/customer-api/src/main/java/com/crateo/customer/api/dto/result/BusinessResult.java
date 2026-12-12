package com.crateo.customer.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code CustomerApi.createBusiness} and {@code CustomerApi.getBusiness}.
 *
 * @param businessId the business
 * @param name       its name, as stored (trimmed)
 */
public record BusinessResult(@NotNull UUID businessId, @NotBlank String name) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} is null or {@code name}
     *                         is blank
     */
    public BusinessResult {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(name, FIELD_NAME);
    }
}
