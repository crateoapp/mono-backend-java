package com.crateo.verification.core.model;

import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_REQUEST;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MAX_OPERATION_LENGTH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * What {@code CommandIdempotency.call} needs to run a challenge command once per key.
 *
 * @param operation      the command's stable name, e.g. {@code OPERATION_VERIFY_EMAIL}
 * @param idempotencyKey the command's idempotency key
 * @param request        the command; a repeat must be equal to it
 */
public record IdempotentRequest(
        @NotBlank @Size(max = MAX_OPERATION_LENGTH) String operation,
        @NotNull IdempotencyKey idempotencyKey,
        @NotNull Object request
) {

    /**
     * Bean Validation doesn't run when a record is built, so these checks make sure no invalid request exists.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, or {@code operation} is
     *                         blank or longer than {@code MAX_OPERATION_LENGTH}
     */
    public IdempotentRequest {
        Guards.requireNotBlank(operation, FIELD_OPERATION);
        Guards.requireMaxLength(operation, MAX_OPERATION_LENGTH, FIELD_OPERATION);
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(request, FIELD_REQUEST);
    }
}
