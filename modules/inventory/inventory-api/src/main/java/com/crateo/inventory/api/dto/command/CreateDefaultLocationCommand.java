package com.crateo.inventory.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Creates a new business's default location, as the sign-up saga does. Inventory chooses the location's ID; a retry
 * with the same key returns it again.
 *
 * @param idempotencyKey the command's key, e.g. the sign-up ID; a repeat returns the first result
 * @param businessId     the business the location belongs to
 * @param createdBy      the user creating it, the business's owner
 */
public record CreateDefaultLocationCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull UUID businessId,
        @NotNull UUID createdBy
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null
     */
    public CreateDefaultLocationCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
    }
}
