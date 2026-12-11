package com.crateo.customer.core.service;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.result.CreateBusinessResult;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;
import org.springframework.validation.annotation.Validated;

/**
 * Creates businesses, the tenants.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface BusinessService {

    /**
     * Creates the business {@code command.businessId()} in one {@code @CustomerTransactional} transaction, once per
     * {@code command.idempotencyKey()}: the first call stores the trimmed name, the currency {@code NGN} and
     * {@code createdBy}; a repeat with the same command returns the first result and writes nothing. The caller must
     * already run in {@code TenantContext.callAs(command.businessId())}, entered before the transaction starts, since
     * the idempotency record is kept per tenant.
     *
     * @param command what to create
     * @return the created business
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when no tenant scope is active
     */
    @NonNull
    CreateBusinessResult create(@NotNull @Valid CreateBusinessCommand command);
}
