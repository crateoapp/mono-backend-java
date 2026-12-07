package com.crateo.persistence;

import static com.crateo.AppTestConstants.INTEGRATION;
import static com.crateo.platform.core.CoreConstants.CHANGELOG_PATH_FORMAT;
import static com.crateo.platform.core.CoreConstants.POOL_NAME_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.core.persistence.CrateoDatabaseProperties;
import com.crateo.platform.core.persistence.ModuleDatabaseProperties;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ReflectionUtils;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Boots the whole application against a real MySQL prepared by the same init script as local development
 * ({@code infra/mysql/init/01-crateo-schemas.sql}) and checks every module's persistence wiring: its own pool, schema
 * and user, its own Liquibase run, an {@code EntityManagerFactory} and transaction manager that belong together, and
 * a {@code @<Module>Transactional} that names that transaction manager. Also proves a plain {@code @Transactional}
 * fails rather than silently using one module's database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(ModulePersistenceWiringTest.ProbeConfig.class)
@Tag(INTEGRATION)
@Testcontainers
class ModulePersistenceWiringTest {

    private static final String MYSQL_IMAGE = "mysql:8.4";
    private static final int MYSQL_PORT = 3306;
    private static final Path INIT_SCRIPT = Path.of("..", "infra", "mysql", "init", "01-crateo-schemas.sql");
    /** World-readable: MySQL's entrypoint runs init scripts as the {@code mysql} user, whatever the host file mode. */
    private static final int INIT_SCRIPT_MODE = 0644;
    private static final String INIT_SCRIPT_TARGET = "/docker-entrypoint-initdb.d/01-crateo-schemas.sql";
    private static final String DB_HOST_PROPERTY = "crateo.db.host";
    private static final String DB_PORT_PROPERTY = "crateo.db.port";
    private static final String FACTORY_BEAN_PREFIX = "&";
    private static final String READ_COMMITTED = "READ-COMMITTED";
    private static final String ISOLATION_SQL = "SELECT @@transaction_isolation";
    private static final String DATABASE_SQL = "SELECT DATABASE()";
    private static final String CURRENT_USER_SQL = "SELECT SUBSTRING_INDEX(CURRENT_USER(), '@', 1)";
    private static final String CHANGELOG_LOCK_SQL = "SELECT COUNT(*) FROM DATABASECHANGELOGLOCK";
    private static final String ONE_LOCK_ROW = "1";
    private static final int FIRST_COLUMN = 1;
    private static final List<ModuleWiring> MODULES = ModuleWiring.ALL;

    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer(MYSQL_IMAGE)
            .withCopyFileToContainer(MountableFile.forHostPath(INIT_SCRIPT, INIT_SCRIPT_MODE), INIT_SCRIPT_TARGET);

    private final ApplicationContext context;
    private final CrateoDatabaseProperties properties;
    private final PlainTransactionalProbe plainTransactionalProbe;

    /**
     * Creates the test with beans from the booted application context.
     *
     * @param context                 the application context
     * @param properties              the bound {@code crateo.db} settings
     * @param plainTransactionalProbe the test-only bean with a plain {@code @Transactional}
     */
    @Autowired
    ModulePersistenceWiringTest(ApplicationContext context, CrateoDatabaseProperties properties,
                                PlainTransactionalProbe plainTransactionalProbe) {
        this.context = context;
        this.properties = properties;
        this.plainTransactionalProbe = plainTransactionalProbe;
    }

    /**
     * Points {@code crateo.db} at the container; every module's schema, user and password come from
     * {@code application.yml}'s local defaults, which match the init script.
     *
     * @param registry the dynamic property registry
     */
    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add(DB_HOST_PROPERTY, MYSQL::getHost);
        registry.add(DB_PORT_PROPERTY, () -> MYSQL.getMappedPort(MYSQL_PORT));
    }

    /**
     * Verifies there are exactly nine modules wired, one pool each, so a module can't be left out of the list.
     */
    @Test
    void everyModuleHasItsOwnPool() {
        assertThat(context.getBeansOfType(HikariDataSource.class)).hasSameSizeAs(MODULES);
        assertThat(context.getBeansOfType(JpaTransactionManager.class)).hasSameSizeAs(MODULES);
    }

    /**
     * Verifies the module's pool is named after it and connects to its own schema, as its own user, at
     * {@code READ-COMMITTED}.
     *
     * @param wiring the module under test
     * @throws SQLException when a query fails
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void poolConnectsToOwnSchemaAsOwnUser(ModuleWiring wiring) throws SQLException {
        HikariDataSource dataSource = context.getBean(wiring.dataSource(), HikariDataSource.class);
        ModuleDatabaseProperties settings = properties.module(wiring.module());

        assertThat(dataSource.getPoolName()).isEqualTo(String.format(POOL_NAME_FORMAT, wiring.module()));
        assertThat(queryString(dataSource, DATABASE_SQL)).isEqualTo(settings.schema());
        assertThat(queryString(dataSource, CURRENT_USER_SQL)).isEqualTo(settings.username());
        assertThat(queryString(dataSource, ISOLATION_SQL)).isEqualTo(READ_COMMITTED);
    }

    /**
     * Verifies the module's Liquibase run uses its own changelog and pool, and left its tracking tables in the
     * module's own schema.
     *
     * @param wiring the module under test
     * @throws SQLException when a query fails
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void liquibaseRanInOwnSchema(ModuleWiring wiring) throws SQLException {
        SpringLiquibase liquibase = context.getBean(wiring.liquibase(), SpringLiquibase.class);
        HikariDataSource dataSource = context.getBean(wiring.dataSource(), HikariDataSource.class);

        assertThat(liquibase.getChangeLog()).isEqualTo(String.format(CHANGELOG_PATH_FORMAT, wiring.module()));
        assertThat(liquibase.getDataSource()).isSameAs(dataSource);
        assertThat(queryString(dataSource, CHANGELOG_LOCK_SQL)).isEqualTo(ONE_LOCK_ROW);
    }

    /**
     * Verifies the module's {@code EntityManagerFactory} is its own persistence unit on its own pool, and its
     * transaction manager drives that factory and no other.
     *
     * @param wiring the module under test
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void transactionManagerUsesOwnEntityManagerFactory(ModuleWiring wiring) {
        LocalContainerEntityManagerFactoryBean factoryBean = context.getBean(
                FACTORY_BEAN_PREFIX + wiring.entityManagerFactory(), LocalContainerEntityManagerFactoryBean.class);
        EntityManagerFactory entityManagerFactory =
                context.getBean(wiring.entityManagerFactory(), EntityManagerFactory.class);
        JpaTransactionManager transactionManager =
                context.getBean(wiring.transactionManager(), JpaTransactionManager.class);

        assertThat(factoryBean.getPersistenceUnitName()).isEqualTo(wiring.module());
        assertThat(factoryBean.getDataSource()).isSameAs(context.getBean(wiring.dataSource()));
        assertThat(transactionManager.getEntityManagerFactory()).isSameAs(entityManagerFactory);
    }

    /**
     * Verifies {@code @<Module>Transactional} names the module's own transaction manager (catching a copy-paste
     * from another module) and passes {@code readOnly} and {@code isolation} through to {@code @Transactional}.
     *
     * @param wiring the module under test
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void transactionalAnnotationTargetsOwnTransactionManager(ModuleWiring wiring) {
        Method probe = Objects.requireNonNull(ReflectionUtils.findMethod(TransactionalProbes.class, wiring.module()));

        assertThat(probe.isAnnotationPresent(wiring.transactionalAnnotation())).isTrue();
        Transactional transactional = AnnotatedElementUtils.findMergedAnnotation(probe, Transactional.class);
        assertThat(transactional).isNotNull();
        assertThat(transactional.transactionManager()).isEqualTo(wiring.transactionManager());
        assertThat(transactional.readOnly()).isTrue();
        assertThat(transactional.isolation()).isEqualTo(Isolation.REPEATABLE_READ);
        assertThat(context.containsBean(transactional.transactionManager())).isTrue();
    }

    /**
     * Verifies a plain {@code @Transactional} fails on its first call, because no transaction manager is primary.
     */
    @Test
    void plainTransactionalFails() {
        assertThatThrownBy(plainTransactionalProbe::run).isInstanceOf(NoUniqueBeanDefinitionException.class);
    }

    /**
     * Runs {@code sql} on a pooled connection and returns the first column of the first row as text.
     *
     * @param dataSource the pool to use
     * @param sql        the query
     * @return the value
     * @throws SQLException when the query fails
     */
    private static String queryString(HikariDataSource dataSource, String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getString(FIRST_COLUMN);
        }
    }

    /**
     * Adds the test-only {@code PlainTransactionalProbe} bean to the application context.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class ProbeConfig {

        /**
         * Creates the probe bean, proxied by Spring's transaction support like any module service.
         *
         * @return the probe
         */
        @Bean
        PlainTransactionalProbe plainTransactionalProbe() {
            return new PlainTransactionalProbe();
        }
    }
}
