package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.CoreConstants.JDBC_URL_FORMAT;
import static com.crateo.platform.core.CoreConstants.JDBC_URL_WITH_PARAMETERS_FORMAT;
import static com.crateo.platform.core.CoreConstants.POOL_NAME_FORMAT;
import static com.crateo.platform.core.CoreTestConstants.INTEGRATION;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_PASSWORD;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_SCHEMA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ALPHA_USER;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.BETA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.BETA_PASSWORD;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.BETA_SCHEMA;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.BETA_USER;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ENTITY_PACKAGE;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.NO_URL_PARAMETERS;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.defaultPool;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.core.persistence.testentity.StockMovement;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLSyntaxErrorException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Runs {@code ModulePersistenceFactory} against a real MySQL with two modules, {@code alpha} and {@code beta}, each
 * with its own schema and a user granted that schema only, as in production. Proves isolation level, schema and user
 * separation, per-schema Liquibase runs, the snake_case mapping, module-scoped transactions and per-transaction
 * isolation levels.
 */
@Tag(INTEGRATION)
@Testcontainers
class ModulePersistenceIntegrationTest {

    private static final String MYSQL_IMAGE = "mysql:8.4";
    private static final String ROOT_USER = "root";
    private static final int MYSQL_PORT = 3306;
    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String READ_COMMITTED = "READ-COMMITTED";
    private static final String USER_HOST_FORMAT = "%s@%%";
    private static final String CREATE_SCHEMA_SQL = "CREATE DATABASE %s";
    private static final String CREATE_USER_SQL = "CREATE USER '%s'@'%%' IDENTIFIED BY '%s'";
    private static final String GRANT_SQL = "GRANT ALL PRIVILEGES ON %s.* TO '%s'@'%%'";
    private static final String ISOLATION_SQL = "SELECT @@transaction_isolation";
    private static final String DATABASE_SQL = "SELECT DATABASE()";
    private static final String CURRENT_USER_SQL = "SELECT CURRENT_USER()";
    private static final String FOREIGN_SCHEMA_SQL = "SELECT COUNT(*) FROM %s.DATABASECHANGELOG";
    private static final String CHANGELOG_IDS_SQL = "SELECT ID FROM %s.DATABASECHANGELOG ORDER BY ORDEREXECUTED";
    private static final String MOVEMENT_BUSINESS_SQL =
            "SELECT business_id FROM crateo_alpha.stock_movement WHERE id = %d";
    private static final String ALPHA_TABLE_CHANGESET = "alpha-001-create-stock-movement";
    private static final String ALPHA_PROBE_CHANGESET = "alpha-002-probe-analytics";
    private static final String BETA_TABLE_CHANGESET = "beta-001-create-marker";
    private static final long COMMITTED_ID = 1L;
    private static final long ROLLED_BACK_ID = 2L;
    private static final long BUSINESS_ID = 42L;
    private static final int FIRST_COLUMN = 1;
    private static final int SINGLE_CONNECTION = 1;
    private static final String REPEATABLE_READ = "REPEATABLE-READ";
    private static final String CONNECTION_ID_SQL = "SELECT CONNECTION_ID()";

    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer(MYSQL_IMAGE);

    private static ModulePersistenceFactory factory;
    private static HikariDataSource alphaDataSource;
    private static HikariDataSource betaDataSource;
    private static LocalContainerEntityManagerFactoryBean alphaEntityManagerFactory;

    /**
     * As root, creates the {@code alpha} and {@code beta} schemas and users; then builds both modules' pools, runs
     * both changelogs and starts {@code alpha}'s {@code EntityManagerFactory}, in the order the module configs use.
     *
     * @throws Exception when the database setup or Liquibase fails
     */
    @BeforeAll
    static void setUp() throws Exception {
        createModuleSchema(ALPHA_SCHEMA, ALPHA_USER, ALPHA_PASSWORD);
        createModuleSchema(BETA_SCHEMA, BETA_USER, BETA_PASSWORD);
        factory = new ModulePersistenceFactory(properties(MYSQL.getHost(), mappedPort(), URL_PARAMETERS));
        alphaDataSource = factory.dataSource(ALPHA);
        betaDataSource = factory.dataSource(BETA);
        runLiquibase(ALPHA, alphaDataSource);
        runLiquibase(BETA, betaDataSource);
        alphaEntityManagerFactory = factory.entityManagerFactory(ALPHA, alphaDataSource, ENTITY_PACKAGE);
        alphaEntityManagerFactory.afterPropertiesSet();
    }

    /**
     * Closes the {@code EntityManagerFactory} and both pools.
     */
    @AfterAll
    static void tearDown() {
        alphaEntityManagerFactory.destroy();
        alphaDataSource.close();
        betaDataSource.close();
    }

    /**
     * Verifies each pool connects as its own user to its own schema at {@code READ-COMMITTED}.
     *
     * @throws SQLException when a query fails
     */
    @Test
    void eachPoolUsesItsOwnSchemaUserAndReadCommitted() throws SQLException {
        assertThat(queryString(alphaDataSource, ISOLATION_SQL)).isEqualTo(READ_COMMITTED);
        assertThat(queryString(alphaDataSource, DATABASE_SQL)).isEqualTo(ALPHA_SCHEMA);
        assertThat(queryString(alphaDataSource, CURRENT_USER_SQL)).isEqualTo(String.format(USER_HOST_FORMAT,
                ALPHA_USER));
        assertThat(queryString(betaDataSource, ISOLATION_SQL)).isEqualTo(READ_COMMITTED);
        assertThat(queryString(betaDataSource, DATABASE_SQL)).isEqualTo(BETA_SCHEMA);
        assertThat(queryString(betaDataSource, CURRENT_USER_SQL)).isEqualTo(String.format(USER_HOST_FORMAT,
                BETA_USER));
    }

    /**
     * Verifies the pool takes its name, URL, sizes and {@code crateo.db.pool} timeouts from the settings.
     */
    @Test
    void poolIsConfiguredFromSettings() {
        PoolProperties pool = defaultPool();
        ModuleDatabaseProperties settings = properties().module(ALPHA);
        String baseUrl = String.format(JDBC_URL_FORMAT, MYSQL.getHost(), mappedPort(), ALPHA_SCHEMA);

        assertThat(alphaDataSource.getPoolName()).isEqualTo(String.format(POOL_NAME_FORMAT, ALPHA));
        assertThat(alphaDataSource.getJdbcUrl())
                .isEqualTo(String.format(JDBC_URL_WITH_PARAMETERS_FORMAT, baseUrl, URL_PARAMETERS));
        assertThat(alphaDataSource.getMaximumPoolSize()).isEqualTo(settings.maxPoolSize());
        assertThat(alphaDataSource.getMinimumIdle()).isEqualTo(settings.minIdle());
        assertThat(alphaDataSource.getConnectionTimeout()).isEqualTo(pool.connectionTimeout().toMillis());
        assertThat(alphaDataSource.getIdleTimeout()).isEqualTo(pool.idleTimeout().toMillis());
        assertThat(alphaDataSource.getMaxLifetime()).isEqualTo(pool.maxLifetime().toMillis());
        assertThat(alphaDataSource.getLeakDetectionThreshold()).isEqualTo(pool.leakDetectionThreshold().toMillis());
    }

    /**
     * Verifies that without {@code urlParameters} the URL ends at the schema, and the pool still connects.
     *
     * @throws SQLException when the query fails
     */
    @Test
    void urlWithoutParametersEndsAtSchema() throws SQLException {
        ModulePersistenceFactory plainFactory =
                new ModulePersistenceFactory(properties(MYSQL.getHost(), mappedPort(), NO_URL_PARAMETERS));
        try (HikariDataSource plain = plainFactory.dataSource(BETA)) {
            assertThat(plain.getJdbcUrl())
                    .isEqualTo(String.format(JDBC_URL_FORMAT, MYSQL.getHost(), mappedPort(), BETA_SCHEMA));
            assertThat(queryString(plain, DATABASE_SQL)).isEqualTo(BETA_SCHEMA);
        }
    }

    /**
     * Verifies a module's user cannot read another module's schema.
     */
    @Test
    void moduleUserIsDeniedOtherSchema() {
        String foreignQuery = String.format(FOREIGN_SCHEMA_SQL, BETA_SCHEMA);
        assertThatThrownBy(() -> queryString(alphaDataSource, foreignQuery))
                .isInstanceOf(SQLSyntaxErrorException.class);
    }

    /**
     * Verifies each module's changelog ran in its own schema, with its own {@code DATABASECHANGELOG}.
     *
     * @throws SQLException when a query fails
     */
    @Test
    void liquibaseTracksEachModuleInItsOwnSchema() throws SQLException {
        assertThat(queryStrings(alphaDataSource, String.format(CHANGELOG_IDS_SQL, ALPHA_SCHEMA)))
                .containsExactly(ALPHA_TABLE_CHANGESET, ALPHA_PROBE_CHANGESET);
        assertThat(queryStrings(betaDataSource, String.format(CHANGELOG_IDS_SQL, BETA_SCHEMA)))
                .containsExactly(BETA_TABLE_CHANGESET);
    }

    /**
     * Verifies Liquibase analytics were switched off while the changelog ran.
     */
    @Test
    void liquibaseRunsWithAnalyticsDisabled() {
        assertThat(AnalyticsProbeChange.observed()).isFalse();
    }

    /**
     * Verifies the module's transaction manager commits an entity into the snake_case table, and a rolled-back
     * transaction leaves nothing behind.
     *
     * @throws SQLException when a query fails
     */
    @Test
    void transactionManagerCommitsAndRollsBackInModuleSchema() throws SQLException {
        EntityManagerFactory entityManagerFactory = alphaEntityManagerFactory.getObject();
        JpaTransactionManager transactionManager = factory.transactionManager(entityManagerFactory);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> persist(transactionManager,
                new StockMovement(COMMITTED_ID, BUSINESS_ID)));
        transaction.executeWithoutResult(status -> {
            persist(transactionManager, new StockMovement(ROLLED_BACK_ID, BUSINESS_ID));
            status.setRollbackOnly();
        });

        assertThat(queryStrings(alphaDataSource, String.format(MOVEMENT_BUSINESS_SQL, COMMITTED_ID)))
                .containsExactly(String.valueOf(BUSINESS_ID));
        assertThat(queryStrings(alphaDataSource, String.format(MOVEMENT_BUSINESS_SQL, ROLLED_BACK_ID))).isEmpty();
    }

    /**
     * Verifies a transaction started at {@code REPEATABLE_READ} (what {@code @<Module>Transactional(isolation = ...)}
     * asks for) runs at that level, and that its connection goes back to the pool at {@code READ-COMMITTED}. The pool
     * holds a single connection, so the check afterwards is on the same physical connection.
     *
     * @throws SQLException when a query fails
     */
    @Test
    void customIsolationAppliesAndIsResetOnRelease() throws SQLException {
        CrateoDatabaseProperties singleConnection = new CrateoDatabaseProperties(MYSQL.getHost(), mappedPort(),
                URL_PARAMETERS, defaultPool(), Map.of(ALPHA, new ModuleDatabaseProperties(ALPHA_SCHEMA, ALPHA_USER,
                ALPHA_PASSWORD, SINGLE_CONNECTION, SINGLE_CONNECTION)));
        ModulePersistenceFactory singleFactory = new ModulePersistenceFactory(singleConnection);
        try (HikariDataSource pool = singleFactory.dataSource(ALPHA)) {
            LocalContainerEntityManagerFactoryBean emfBean =
                    singleFactory.entityManagerFactory(ALPHA, pool, ENTITY_PACKAGE);
            emfBean.afterPropertiesSet();
            try {
                JpaTransactionManager transactionManager = singleFactory.transactionManager(emfBean.getObject());
                transactionManager.afterPropertiesSet();
                TransactionTemplate transaction = new TransactionTemplate(transactionManager);
                transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);

                List<String> inside = transaction.execute(status -> List.of(
                        nativeQueryString(transactionManager, ISOLATION_SQL),
                        nativeQueryString(transactionManager, CONNECTION_ID_SQL)));

                assertThat(inside).isNotNull();
                assertThat(inside.getFirst()).isEqualTo(REPEATABLE_READ);
                assertThat(queryString(pool, CONNECTION_ID_SQL)).isEqualTo(inside.getLast());
                assertThat(queryString(pool, ISOLATION_SQL)).isEqualTo(READ_COMMITTED);
            } finally {
                emfBean.destroy();
            }
        }
    }

    /**
     * Runs {@code sql} as a native query on the connection of the current transaction of
     * {@code transactionManager} and returns the single value as text.
     *
     * @param transactionManager the module's transaction manager
     * @param sql                the query
     * @return the value
     */
    private static String nativeQueryString(JpaTransactionManager transactionManager, String sql) {
        EntityManager entityManager =
                EntityManagerFactoryUtils.getTransactionalEntityManager(transactionManager.getEntityManagerFactory());
        return String.valueOf(entityManager.createNativeQuery(sql).getSingleResult());
    }

    /**
     * Persists {@code movement} with the entity manager bound to the current transaction of
     * {@code transactionManager}.
     *
     * @param transactionManager the module's transaction manager
     * @param movement           the entity to persist
     */
    private static void persist(JpaTransactionManager transactionManager, StockMovement movement) {
        EntityManagerFactory entityManagerFactory = transactionManager.getEntityManagerFactory();
        EntityManagerFactoryUtils.getTransactionalEntityManager(entityManagerFactory).persist(movement);
    }

    /**
     * As root, creates {@code schema} and {@code user}, granting the user that schema only.
     *
     * @param schema   the schema to create
     * @param user     the user to create
     * @param password the user's password
     * @throws SQLException when a statement fails
     */
    private static void createModuleSchema(String schema, String user, String password) throws SQLException {
        try (Connection root = DriverManager.getConnection(MYSQL.getJdbcUrl(), ROOT_USER, MYSQL.getPassword());
             Statement statement = root.createStatement()) {
            statement.execute(String.format(CREATE_SCHEMA_SQL, schema));
            statement.execute(String.format(CREATE_USER_SQL, user, password));
            statement.execute(String.format(GRANT_SQL, schema, user));
        }
    }

    /**
     * Runs {@code module}'s changelog through the factory's Liquibase bean, as Spring would at startup.
     *
     * @param module     the module name
     * @param dataSource the module's pool
     * @throws Exception when Liquibase fails
     */
    private static void runLiquibase(String module, HikariDataSource dataSource) throws Exception {
        SpringLiquibase liquibase = factory.liquibase(module, dataSource);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        liquibase.afterPropertiesSet();
    }

    /**
     * Returns the port MySQL is reachable on from the test.
     *
     * @return the mapped MySQL port
     */
    private static int mappedPort() {
        return MYSQL.getMappedPort(MYSQL_PORT);
    }

    /**
     * Runs {@code sql} on a pooled connection and returns the first column of the first row.
     *
     * @param dataSource the pool to use
     * @param sql        the query
     * @return the value
     * @throws SQLException when the query fails
     */
    private static String queryString(HikariDataSource dataSource, String sql) throws SQLException {
        return queryStrings(dataSource, sql).getFirst();
    }

    /**
     * Runs {@code sql} on a pooled connection and returns the first column of every row.
     *
     * @param dataSource the pool to use
     * @param sql        the query
     * @return the values, in row order
     * @throws SQLException when the query fails
     */
    private static List<String> queryStrings(HikariDataSource dataSource, String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            List<String> values = new ArrayList<>();
            while (rows.next()) {
                values.add(rows.getString(FIRST_COLUMN));
            }
            return values;
        }
    }
}
