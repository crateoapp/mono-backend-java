package com.crateo.customer.api;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.api.dto.result.SuppliersResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * CustomerModule's port for other modules. Treat every call as remote: today a local adapter answers it in this
 * process, after a split an HTTP client does. The caller holds no {@code TenantContext} scope when it calls, or the
 * scope of the business it names: the adapter sets the scope each call needs, as a remote service would.
 */
public interface CustomerApi {

    /**
     * Returns business {@code query.businessId()}'s details. Changes nothing.
     *
     * @param query the business
     * @return its ID and name
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_NOT_FOUND} when no such business
     *                                                             exists
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    BusinessResult getBusiness(@NotNull @Valid BusinessQuery query);

    /**
     * Creates the business {@code command.businessId()} named {@code command.name()}, with currency {@code NGN}.
     * Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first result without creating
     * anything.
     *
     * @param command what to create
     * @return the created business's ID and stored name
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    BusinessResult createBusiness(@NotNull @Valid CreateBusinessCommand command);

    /**
     * Returns which of {@code query.supplierIds()} are suppliers of business {@code query.businessId()}, active or
     * not, with their names. Changes nothing.
     *
     * @param query the business and the IDs to look up
     * @return the matching suppliers, possibly none
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    SuppliersResult findSuppliers(@NotNull @Valid SuppliersQuery query);
}
