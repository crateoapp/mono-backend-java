package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_MODULE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DB_PROPERTIES_PREFIX;
import static com.crateo.platform.core.persistence.PersistenceConstants.MAX_PORT;
import static com.crateo.platform.core.persistence.PersistenceConstants.MIN_PORT;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_MISSING_MODULE_DB;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The MySQL server shared by every module, and each module's own settings, bound from {@code crateo.db}. Validated at
 * startup, so a missing or out-of-range value stops the app before it opens any connection.
 *
 * @param host           the MySQL host
 * @param port           the MySQL port
 * @param urlParameters  JDBC URL parameters appended to every module's URL, e.g. {@code connectionTimeZone=UTC}; may
 *                       be empty
 * @param pool           connection-pool timeouts shared by every module; defaults apply when {@code crateo.db.pool}
 *                       is absent
 * @param modules        each module's settings, keyed by module name ({@code auth}, {@code inventory}, ...)
 * @param validateSchema whether Hibernate checks every module's mapped tables and columns against its migrated schema
 *                       at startup ({@code crateo.db.validate-schema}); {@code false} when absent. Tests turn it on,
 *                       so an entity that drifts from its Liquibase changeSet fails CI
 */
@Validated
@ConfigurationProperties(prefix = DB_PROPERTIES_PREFIX)
public record CrateoDatabaseProperties(
        @NotBlank String host,
        @Min(MIN_PORT) @Max(MAX_PORT) int port,
        @NotNull String urlParameters,
        @DefaultValue @Valid @NotNull PoolProperties pool,
        @NotEmpty Map<String, @Valid ModuleDatabaseProperties> modules,
        boolean validateSchema
) {

    /**
     * Returns the settings of {@code module}.
     *
     * @param module the module name, e.g. {@code inventory}
     * @return that module's settings
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank
     * @throws IllegalStateException when no settings exist for {@code module}
     */
    public ModuleDatabaseProperties module(@NotBlank String module) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        ModuleDatabaseProperties settings = modules.get(module);
        if (Objects.isNull(settings)) {
            throw new IllegalStateException(String.format(MSG_MISSING_MODULE_DB, module, DB_PROPERTIES_PREFIX, module));
        }
        return settings;
    }
}
