package com.crateo.inventory.core.service;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;
import org.springframework.validation.annotation.Validated;

/**
 * Creates locations, a business's warehouses and branches.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface LocationService {

    /**
     * Creates the default location of business {@code command.businessId()} in one {@code @InventoryTransactional}
     * transaction, once per {@code command.idempotencyKey()}: the first call stores an active {@code WAREHOUSE}
     * named {@code DEFAULT_LOCATION_NAME} with a new UUIDv7 and {@code createdBy}; a repeat with the same command
     * returns the first location's ID and writes nothing. The caller must already run in
     * {@code TenantContext.callAs(command.businessId())}, entered before the transaction starts, since the location
     * and the idempotency record belong to that tenant.
     *
     * @param command what to create
     * @return the created location
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when no tenant scope is active
     */
    @NonNull
    CreateDefaultLocationResult createDefault(@NotNull @Valid CreateDefaultLocationCommand command);
}
