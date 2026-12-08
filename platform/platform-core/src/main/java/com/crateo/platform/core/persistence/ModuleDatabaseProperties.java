package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MIN_IDLE;
import static com.crateo.platform.core.persistence.PersistenceConstants.MASKED_SECRET;
import static com.crateo.platform.core.persistence.PersistenceConstants.MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.MIN_IDLE_CONNECTIONS;
import static com.crateo.platform.core.persistence.PersistenceConstants.MIN_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.MODULE_DB_TO_STRING_FORMAT;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Database settings for one module, bound from {@code crateo.db.modules.<module>}. Each module connects to its own
 * schema with its own user, which has rights on that schema only.
 *
 * @param schema      the module's schema, e.g. {@code crateo_inventory} ({@code crateo_txn} for transaction)
 * @param username    the module's database user
 * @param password    the module's database password; never logged, see {@code toString}
 * @param maxPoolSize the most connections the module's pool may open
 * @param minIdle     the idle connections the pool keeps open
 */
public record ModuleDatabaseProperties(
        @NotBlank String schema,
        @NotBlank String username,
        @NotBlank String password,
        @DefaultValue(DEFAULT_MAX_POOL_SIZE) @Min(MIN_POOL_SIZE) @Max(MAX_POOL_SIZE) int maxPoolSize,
        @DefaultValue(DEFAULT_MIN_IDLE) @Min(MIN_IDLE_CONNECTIONS) @Max(MAX_POOL_SIZE) int minIdle
) {

    /**
     * Describes the settings with {@code password} masked, so the record is safe to log or show in errors.
     *
     * @return the settings without the password
     */
    @Override
    public String toString() {
        return String.format(MODULE_DB_TO_STRING_FORMAT, schema, username, MASKED_SECRET, maxPoolSize, minIdle);
    }
}
