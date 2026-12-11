package com.crateo.inventory.api;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * InventoryModule's command port for other modules. Treat every call as remote: today a local adapter answers it in
 * this process, after a split an HTTP client does. The caller holds no {@code TenantContext} scope when it calls: the
 * adapter sets the scope each command needs, as a remote service would.
 */
public interface InventoryCommandApi {

    /**
     * Creates the default location of business {@code command.businessId()}: an active warehouse named
     * {@code Main warehouse}. Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first
     * location's ID without creating another.
     *
     * @param command what to create
     * @return the created location
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    CreateDefaultLocationResult createDefaultLocation(@NotNull @Valid CreateDefaultLocationCommand command);
}
