package com.crateo.customer.api;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.result.CreateBusinessResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * CustomerModule's port for other modules. Treat every call as remote: today a local adapter answers it in this
 * process, after a split an HTTP client does. The caller holds no {@code TenantContext} scope when it calls: the
 * adapter sets the scope each command needs, as a remote service would.
 */
public interface CustomerApi {

    /**
     * Creates the business {@code command.businessId()} named {@code command.name()}, with currency {@code NGN}.
     * Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first result without creating
     * anything.
     *
     * @param command what to create
     * @return the created business
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    CreateBusinessResult createBusiness(@NotNull @Valid CreateBusinessCommand command);
}
