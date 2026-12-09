package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_CONNECTION_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_IDLE_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_LEAK_DETECTION_THRESHOLD;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_LIFETIME;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MIN_IDLE;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import org.springframework.boot.convert.DurationStyle;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Shared values for the persistence tests, so every test builds {@code CrateoDatabaseProperties} the same way.
 */
final class PersistenceTestFixtures {

    static final String ALPHA = "alpha";
    static final String BETA = "beta";
    static final String UNKNOWN_MODULE = "unknown";
    static final String ALPHA_SCHEMA = "crateo_alpha";
    static final String BETA_SCHEMA = "crateo_beta";
    static final String ALPHA_USER = "crateo_alpha";
    static final String BETA_USER = "crateo_beta";
    static final String ALPHA_PASSWORD = "alpha-secret";
    static final String BETA_PASSWORD = "beta-secret";
    static final String HOST = "localhost";
    static final int PORT = 3306;
    static final String URL_PARAMETERS = "connectionTimeZone=UTC";
    static final String NO_URL_PARAMETERS = "";
    static final String BLANK = "   ";
    static final String ENTITY_PACKAGE = "com.crateo.platform.core.persistence.testentity";
    static final String ROOT_USER = "root";
    static final String CREATE_SCHEMA_SQL = "CREATE DATABASE %s";
    static final String CREATE_USER_SQL = "CREATE USER '%s'@'%%' IDENTIFIED BY '%s'";
    static final String GRANT_SQL = "GRANT ALL PRIVILEGES ON %s.* TO '%s'@'%%'";

    /**
     * Not instantiable.
     */
    private PersistenceTestFixtures() {
    }

    /**
     * Returns the pool timeouts {@code crateo.db.pool} binds to when it is absent.
     *
     * @return the default {@code PoolProperties}
     */
    static PoolProperties defaultPool() {
        return new PoolProperties(
                DurationStyle.detectAndParse(DEFAULT_CONNECTION_TIMEOUT),
                DurationStyle.detectAndParse(DEFAULT_IDLE_TIMEOUT),
                DurationStyle.detectAndParse(DEFAULT_MAX_LIFETIME),
                DurationStyle.detectAndParse(DEFAULT_LEAK_DETECTION_THRESHOLD));
    }

    /**
     * Returns settings for {@code schema} with the default pool sizes.
     *
     * @param schema   the module's schema
     * @param username the module's user
     * @param password the module's password
     * @return the module settings
     */
    static ModuleDatabaseProperties moduleSettings(String schema, String username, String password) {
        return new ModuleDatabaseProperties(schema, username, password,
                Integer.parseInt(DEFAULT_MAX_POOL_SIZE), Integer.parseInt(DEFAULT_MIN_IDLE));
    }

    /**
     * Returns properties for {@code host}:{@code port} with the {@code alpha} and {@code beta} modules.
     *
     * @param host          the MySQL host
     * @param port          the MySQL port
     * @param urlParameters the JDBC URL parameters
     * @return the database properties
     */
    static CrateoDatabaseProperties properties(String host, int port, String urlParameters) {
        return new CrateoDatabaseProperties(host, port, urlParameters, defaultPool(), Map.of(
                ALPHA, moduleSettings(ALPHA_SCHEMA, ALPHA_USER, ALPHA_PASSWORD),
                BETA, moduleSettings(BETA_SCHEMA, BETA_USER, BETA_PASSWORD)), false);
    }

    /**
     * Returns properties for the default local server with the {@code alpha} and {@code beta} modules.
     *
     * @return the database properties
     */
    static CrateoDatabaseProperties properties() {
        return properties(HOST, PORT, URL_PARAMETERS);
    }

    /**
     * As root on {@code mysql}, creates {@code schema} and {@code user}, granting the user that schema only, as the
     * init script does for each module.
     *
     * @param mysql    the running MySQL container
     * @param schema   the schema to create
     * @param user     the user to create
     * @param password the user's password
     * @throws SQLException when a statement fails
     */
    static void createModuleSchema(MySQLContainer mysql, String schema, String user, String password)
            throws SQLException {
        try (Connection root = DriverManager.getConnection(mysql.getJdbcUrl(), ROOT_USER, mysql.getPassword());
             Statement statement = root.createStatement()) {
            statement.execute(String.format(CREATE_SCHEMA_SQL, schema));
            statement.execute(String.format(CREATE_USER_SQL, user, password));
            statement.execute(String.format(GRANT_SQL, schema, user));
        }
    }
}
