package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.CHANGELOG_PATH_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIBERNATE_SCHEMA_ACTION_NONE;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIBERNATE_SCHEMA_ACTION_VALIDATE;
import static com.crateo.platform.core.persistence.PersistenceConstants.JDBC_BATCH_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.JDBC_URL_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.JDBC_URL_WITH_PARAMETERS_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.POOL_NAME_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.TRANSACTION_ISOLATION;
import static com.crateo.platform.core.persistence.PersistenceConstants.UTC;

import com.crateo.platform.core.tenant.TenantIdentifierResolver;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.cfg.BatchSettings;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.MappingSettings;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.cfg.QuerySettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.support.SQLErrorCodeSQLExceptionTranslator;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.validation.annotation.Validated;

/**
 * Builds the persistence objects for one module: its connection pool, Liquibase run, {@code EntityManagerFactory} and
 * transaction manager. Every module's {@code <Module>PersistenceConfig} calls this, so all nine are configured the
 * same way. Spring Boot's JPA and Liquibase autoconfiguration step aside once these beans exist, which is why the
 * Hibernate settings Boot would normally apply are set here explicitly. Every module also gets the
 * {@code TenantIdentifierResolver}, so its {@code @TenantId} entities are filtered by the current
 * {@code TenantContext}.
 *
 * <p>{@code @Validated}: Spring checks every argument constraint before the method runs and throws
 * {@code ConstraintViolationException} on a violation. This needs a proxyable class, so it must stay a plain non-final
 * class, never a record.
 */
@Validated
public class ModulePersistenceFactory {

    private static final Logger log = LoggerFactory.getLogger(ModulePersistenceFactory.class);

    private final CrateoDatabaseProperties properties;
    private final Map<String, Object> hibernateProperties;

    /**
     * Creates the factory over the bound {@code crateo.db} settings, and the Hibernate settings every module's
     * {@code EntityManagerFactory} shares.
     *
     * @param properties the shared server and per-module database settings
     */
    public ModulePersistenceFactory(CrateoDatabaseProperties properties) {
        this.properties = properties;
        this.hibernateProperties = hibernateProperties(properties.validateSchema());
    }

    /**
     * Returns the Hibernate settings for every module. Liquibase owns the schema, so Hibernate never changes it: the
     * schema action is {@code HIBERNATE_SCHEMA_ACTION_VALIDATE} when {@code validateSchema} is set, which checks mapped
     * tables and columns against the migrated schema at startup, and {@code HIBERNATE_SCHEMA_ACTION_NONE} otherwise.
     *
     * @param validateSchema whether to check the mapping against the schema at startup
     * @return the immutable settings
     */
    private static Map<String, Object> hibernateProperties(boolean validateSchema) {
        String schemaAction = validateSchema ? HIBERNATE_SCHEMA_ACTION_VALIDATE : HIBERNATE_SCHEMA_ACTION_NONE;
        return Map.of(
                SchemaToolingSettings.HBM2DDL_AUTO, schemaAction,
                JdbcSettings.JDBC_TIME_ZONE, UTC,
                MappingSettings.PHYSICAL_NAMING_STRATEGY, PhysicalNamingStrategySnakeCaseImpl.class.getName(),
                BatchSettings.STATEMENT_BATCH_SIZE, JDBC_BATCH_SIZE,
                BatchSettings.ORDER_INSERTS, Boolean.TRUE,
                BatchSettings.ORDER_UPDATES, Boolean.TRUE,
                QuerySettings.FAIL_ON_PAGINATION_OVER_COLLECTION_FETCH, Boolean.TRUE,
                MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, TenantIdentifierResolver.class);
    }

    /**
     * Creates and starts the connection pool for {@code module}, then logs its schema, server and size (never its
     * credentials). Hikari validates the configuration and opens the pool in the constructor, so an invalid setting, a
     * wrong password or an unreachable server fails this bean, and startup, immediately.
     *
     * @param module the module name, e.g. {@code inventory}
     * @return the started pool; Spring closes it on shutdown
     * @throws ConstraintViolationException when {@code module} is blank
     * @throws IllegalStateException        when {@code crateo.db.modules} has no entry for {@code module}
     * @throws IllegalArgumentException     when Hikari rejects a setting
     */
    public HikariDataSource dataSource(@NotBlank String module) {
        ModuleDatabaseProperties settings = properties.module(module);
        HikariDataSource pool = new HikariDataSource(hikariConfig(module, settings));
        log.atInfo().setMessage("Created pool {} for module {} on {} at {}:{} (max {} connections)")
                .addArgument(pool::getPoolName).addArgument(module).addArgument(settings::schema)
                .addArgument(properties::host).addArgument(properties::port).addArgument(settings::maxPoolSize)
                .log();
        return pool;
    }

    /**
     * Creates the Liquibase run for {@code module}, applying
     * {@code db/changelog/<module>/db.changelog-master.yaml} through {@code dataSource}, so the changelog and lock
     * tables live in the module's own schema. It runs when Spring initialises the bean; the module's
     * {@code EntityManagerFactory} must depend on it so Hibernate never starts against an old schema. Liquibase's
     * product analytics are switched off for the run (see {@code AnalyticsDisabledSpringLiquibase}).
     *
     * @param module     the module name, e.g. {@code inventory}
     * @param dataSource the module's own pool
     * @return the Liquibase bean
     * @throws ConstraintViolationException when {@code module} is blank or {@code dataSource} is null
     */
    public SpringLiquibase liquibase(@NotBlank String module, @NotNull DataSource dataSource) {
        SpringLiquibase liquibase = new AnalyticsDisabledSpringLiquibase();
        liquibase.setDataSource(dataSource);
        liquibase.setChangeLog(String.format(CHANGELOG_PATH_FORMAT, module));
        return liquibase;
    }

    /**
     * Creates the {@code EntityManagerFactory} for {@code module}, scanning only {@code packageToScan} for entities so
     * a module can never map another module's tables. Its dialect translates SQL errors by the database's error codes,
     * so a unique-key clash surfaces as {@code DuplicateKeyException} rather than the broader
     * {@code DataIntegrityViolationException}.
     *
     * @param module        the module name, used as the persistence unit name
     * @param dataSource    the module's own pool
     * @param packageToScan the module's {@code core} package, e.g. {@code com.crateo.inventory.core}
     * @return the factory bean
     * @throws ConstraintViolationException when {@code module} or {@code packageToScan} is blank, or
     *                                      {@code dataSource} is null
     */
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(
            @NotBlank String module, @NotNull DataSource dataSource, @NotBlank String packageToScan) {
        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setPersistenceUnitName(module);
        factory.setDataSource(dataSource);
        factory.setPackagesToScan(packageToScan);
        HibernateJpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
        vendorAdapter.getJpaDialect().setJdbcExceptionTranslator(new SQLErrorCodeSQLExceptionTranslator(dataSource));
        factory.setJpaVendorAdapter(vendorAdapter);
        factory.setJpaPropertyMap(hibernateProperties);
        return factory;
    }

    /**
     * Creates the transaction manager for one module's {@code entityManagerFactory}. It is never {@code @Primary}:
     * modules name it through their {@code @<Module>Transactional} annotation, so a write can't silently run in
     * another module's transaction.
     *
     * @param entityManagerFactory the module's {@code EntityManagerFactory}
     * @return the transaction manager
     */
    public JpaTransactionManager transactionManager(@NotNull EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }

    /**
     * Builds the Hikari configuration for {@code module}: pool name {@code crateo-<module>}, the module's own schema
     * and user, its pool size, {@code READ COMMITTED} isolation, and the shared {@code crateo.db.pool} timeouts.
     *
     * @param module   the module name
     * @param settings the module's database settings
     * @return the configuration
     */
    private HikariConfig hikariConfig(String module, ModuleDatabaseProperties settings) {
        PoolProperties pool = properties.pool();
        HikariConfig config = new HikariConfig();
        config.setPoolName(String.format(POOL_NAME_FORMAT, module));
        config.setJdbcUrl(jdbcUrl(settings.schema()));
        config.setUsername(settings.username());
        config.setPassword(settings.password());
        config.setMaximumPoolSize(settings.maxPoolSize());
        config.setMinimumIdle(settings.minIdle());
        config.setTransactionIsolation(TRANSACTION_ISOLATION);
        config.setConnectionTimeout(pool.connectionTimeout().toMillis());
        config.setIdleTimeout(pool.idleTimeout().toMillis());
        config.setMaxLifetime(pool.maxLifetime().toMillis());
        config.setLeakDetectionThreshold(pool.leakDetectionThreshold().toMillis());
        return config;
    }

    /**
     * Builds the JDBC URL for {@code schema} on the shared server, appending {@code urlParameters} when present.
     *
     * @param schema the module's schema
     * @return the JDBC URL
     */
    private String jdbcUrl(String schema) {
        String url = String.format(JDBC_URL_FORMAT, properties.host(), properties.port(), schema);
        if (StringUtils.isBlank(properties.urlParameters())) {
            return url;
        }
        return String.format(JDBC_URL_WITH_PARAMETERS_FORMAT, url, properties.urlParameters().trim());
    }
}
