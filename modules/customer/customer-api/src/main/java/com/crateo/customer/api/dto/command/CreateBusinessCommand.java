package com.crateo.customer.api.dto.command;

import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_NAME_PATTERN;
import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_NAME_REGEX;
import static com.crateo.customer.api.CustomerApiConstants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Creates a business, the tenant, as the sign-up saga does. The caller chooses {@code businessId} (a UUIDv7 from
 * {@code Ids.newId()}), so a retry after a lost reply creates nothing new and the caller already knows the ID.
 *
 * @param idempotencyKey the command's key, e.g. the sign-up ID; a repeat returns the first result
 * @param businessId     the new business's ID
 * @param name           the business name given at sign-up, at least two words ({@code BUSINESS_NAME_REGEX}); stored
 *                       trimmed
 * @param createdBy      the user creating it, the future owner
 */
public record CreateBusinessCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull UUID businessId,
        @NotBlank @Size(max = MAX_BUSINESS_NAME_LENGTH) @Pattern(regexp = BUSINESS_NAME_REGEX) String name,
        @NotNull UUID createdBy
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null, or {@code name} is
     *                         blank, longer than {@code MAX_BUSINESS_NAME_LENGTH} or fewer than two words
     */
    public CreateBusinessCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_BUSINESS_NAME_LENGTH, FIELD_NAME);
        Guards.requireMatches(name, BUSINESS_NAME_PATTERN, FIELD_NAME);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
    }
}
