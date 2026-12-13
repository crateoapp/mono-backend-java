package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_MODULE;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.core.persistence.PersistenceConstants.CHANGELOG_PATH_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DB_PROPERTIES_PREFIX;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIBERNATE_SCHEMA_ACTION_NONE;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIBERNATE_SCHEMA_ACTION_VALIDATE;
import static com.crateo.platform.core.persistence.PersistenceConstants.JDBC_BATCH_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_MISSING_MODULE_DB;
import static com.crateo.platform.core.persistence.PersistenceConstants.UTC;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.BLANK;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ENTITY_PACKAGE;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.UNKNOWN_MODULE;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.tenant.TenantIdentifierResolver;
import jakarta.persistence.EntityManagerFactory;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.hibernate.boot.model.naming.Identifier;
import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.cfg.BatchSettings;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.MappingSettings;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.cfg.QuerySettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.engine.jdbc.env.spi.JdbcEnvironment;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;

/**
 * Unit tests for {@code ModulePersistenceFactory} called directly (no Spring proxy). Argument constraints run only
 * through the proxy, so {@code PersistenceConfigurationTest} covers them. Nothing here opens a connection; the pool
 * itself is covered by {@code ModulePersistenceIntegrationTest}.
 */
class ModulePersistenceFactoryTest {

    private static final String ENTITY_CLASS_NAME = "StockMovement";
    private static final String ENTITY_TABLE_NAME = "stock_movement";
    private static final String FIELD_NAME = "businessId";
    private static final String COLUMN_NAME = "business_id";
    private static final String DUPLICATE_ENTRY = "Duplicate entry 'ada@example.com' for key 'ux_app_user_email'";
    private static final String INSERT_SQL = "insert into app_user (email) values (?)";
    private static final String SQL_STATE_INTEGRITY = "23000";
    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final ModulePersistenceFactory modulePersistenceFactory = new ModulePersistenceFactory(properties());
    private final DataSource dataSource = mock(DataSource.class);

    /**
     * Verifies {@code liquibase} returns the analytics-disabled runner over {@code dataSource}, pointed at the
     * module's own changelog from {@code CHANGELOG_PATH_FORMAT}.
     */
    @Test
    void liquibaseUsesModuleChangelogAndDataSource() {
        SpringLiquibase liquibase = modulePersistenceFactory.liquibase(ALPHA, dataSource);

        assertThat(liquibase).isInstanceOf(AnalyticsDisabledSpringLiquibase.class);
        assertThat(liquibase.getChangeLog()).isEqualTo(String.format(CHANGELOG_PATH_FORMAT, ALPHA));
        assertThat(liquibase.getDataSource()).isSameAs(dataSource);
    }

    /**
     * Verifies {@code entityManagerFactory} names the persistence unit after the module and applies every Hibernate
     * setting Boot would otherwise have set, plus the {@code TenantIdentifierResolver}.
     */
    @Test
    void entityManagerFactoryAppliesModuleSettings() {
        LocalContainerEntityManagerFactoryBean emf =
                modulePersistenceFactory.entityManagerFactory(ALPHA, dataSource, ENTITY_PACKAGE);

        assertThat(emf.getPersistenceUnitName()).isEqualTo(ALPHA);
        assertThat(emf.getDataSource()).isSameAs(dataSource);
        assertThat(emf.getJpaPropertyMap()).contains(
                entry(SchemaToolingSettings.HBM2DDL_AUTO, HIBERNATE_SCHEMA_ACTION_NONE),
                entry(JdbcSettings.JDBC_TIME_ZONE, UTC),
                entry(MappingSettings.PHYSICAL_NAMING_STRATEGY, PhysicalNamingStrategySnakeCaseImpl.class.getName()),
                entry(BatchSettings.STATEMENT_BATCH_SIZE, JDBC_BATCH_SIZE),
                entry(BatchSettings.ORDER_INSERTS, Boolean.TRUE),
                entry(BatchSettings.ORDER_UPDATES, Boolean.TRUE),
                entry(QuerySettings.FAIL_ON_PAGINATION_OVER_COLLECTION_FETCH, Boolean.TRUE),
                entry(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, TenantIdentifierResolver.class));
    }

    /**
     * Verifies the factory's dialect turns a MySQL duplicate-entry error into {@code DuplicateKeyException}, not the
     * broader {@code DataIntegrityViolationException} Hibernate's own translation gives.
     */
    @Test
    void entityManagerFactoryTranslatesDuplicateEntry() {
        LocalContainerEntityManagerFactoryBean emf =
                modulePersistenceFactory.entityManagerFactory(ALPHA, dataSource, ENTITY_PACKAGE);
        SQLException duplicateEntry = new SQLIntegrityConstraintViolationException(DUPLICATE_ENTRY,
                SQL_STATE_INTEGRITY, MYSQL_DUPLICATE_ENTRY);

        DataAccessException translated = emf.getJpaVendorAdapter().getJpaDialect().translateExceptionIfPossible(
                new ConstraintViolationException(DUPLICATE_ENTRY, duplicateEntry, INSERT_SQL, null));

        assertThat(translated).isInstanceOf(DuplicateKeyException.class).hasRootCause(duplicateEntry);
    }

    /**
     * Verifies {@code crateo.db.validate-schema=true} makes Hibernate validate the mapping against the migrated
     * schema ({@code HIBERNATE_SCHEMA_ACTION_VALIDATE}) instead of leaving it alone.
     */
    @Test
    void entityManagerFactoryValidatesSchemaWhenEnabled() {
        CrateoDatabaseProperties defaults = properties();
        CrateoDatabaseProperties validating = new CrateoDatabaseProperties(defaults.host(), defaults.port(),
                defaults.urlParameters(), defaults.pool(), defaults.modules(), true);
        ModulePersistenceFactory validatingModulePersistenceFactory = new ModulePersistenceFactory(validating);

        LocalContainerEntityManagerFactoryBean emf =
                validatingModulePersistenceFactory.entityManagerFactory(ALPHA, dataSource, ENTITY_PACKAGE);

        assertThat(emf.getJpaPropertyMap())
                .containsEntry(SchemaToolingSettings.HBM2DDL_AUTO, HIBERNATE_SCHEMA_ACTION_VALIDATE);
    }

    /**
     * Verifies {@code dataSource} rejects a blank module with {@code COMMON_VALIDATION_FAILED} before any pool is
     * built: {@code CrateoDatabaseProperties} keeps this check, since Spring does not validate the methods of a
     * {@code @ConfigurationProperties} bean.
     */
    @Test
    void dataSourceRejectsBlankModule() {
        assertBlankRejected(() -> modulePersistenceFactory.dataSource(BLANK), FIELD_MODULE);
    }

    /**
     * Verifies {@code dataSource} fails with {@code MSG_MISSING_MODULE_DB} for a module with no settings, before
     * any pool is built.
     */
    @Test
    void dataSourceRejectsUnconfiguredModule() {
        assertThatThrownBy(() -> modulePersistenceFactory.dataSource(UNKNOWN_MODULE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_MISSING_MODULE_DB, UNKNOWN_MODULE, DB_PROPERTIES_PREFIX,
                        UNKNOWN_MODULE));
    }

    /**
     * Verifies {@code transactionManager} wraps the given {@code EntityManagerFactory}.
     */
    @Test
    void transactionManagerWrapsEntityManagerFactory() {
        EntityManagerFactory entityManagerFactory = mock(EntityManagerFactory.class);

        JpaTransactionManager transactionManager = modulePersistenceFactory.transactionManager(entityManagerFactory);

        assertThat(transactionManager.getEntityManagerFactory()).isSameAs(entityManagerFactory);
    }

    /**
     * Guards the switch away from the deprecated {@code CamelCaseToUnderscoresNamingStrategy}: the configured
     * strategy still maps Java names to snake_case.
     */
    @Test
    void namingStrategyMapsCamelCaseToSnakeCase() {
        PhysicalNamingStrategySnakeCaseImpl strategy = new PhysicalNamingStrategySnakeCaseImpl();
        JdbcEnvironment environment = mock(JdbcEnvironment.class);

        Identifier table = strategy.toPhysicalTableName(Identifier.toIdentifier(ENTITY_CLASS_NAME), environment);
        Identifier column = strategy.toPhysicalColumnName(Identifier.toIdentifier(FIELD_NAME), environment);

        assertThat(table.getText()).isEqualTo(ENTITY_TABLE_NAME);
        assertThat(column.getText()).isEqualTo(COLUMN_NAME);
    }

    /**
     * Asserts {@code call} throws {@code COMMON_VALIDATION_FAILED} with {@code MSG_BLANK} for {@code field}.
     *
     * @param call  the factory call under test
     * @param field the field the message must name
     */
    private static void assertBlankRejected(ThrowingCallable call, String field) {
        assertThatThrownBy(call)
                .isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_BLANK, field))
                .extracting(e -> ((CrateoException) e).errorCode())
                .isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
