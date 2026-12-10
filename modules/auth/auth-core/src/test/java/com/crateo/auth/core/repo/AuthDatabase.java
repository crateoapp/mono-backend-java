package com.crateo.auth.core.repo;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_CORE_PACKAGE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.constant.AuditConstants.TABLE_SECURITY_AUDIT_EVENT;
import static com.crateo.auth.core.constant.TokenConstants.TABLE_REFRESH_TOKEN;
import static com.crateo.auth.core.constant.UserConstants.TABLE_APP_USER;
import static com.crateo.auth.core.constant.UserConstants.TABLE_MEMBERSHIP;
import static com.crateo.auth.core.constant.UserConstants.TABLE_MEMBERSHIP_ROLE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_CONNECTION_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_IDLE_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_LEAK_DETECTION_THRESHOLD;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_LIFETIME;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MIN_IDLE;

import com.crateo.platform.core.persistence.CrateoDatabaseProperties;
import com.crateo.platform.core.persistence.ModuleDatabaseProperties;
import com.crateo.platform.core.persistence.ModulePersistenceFactory;
import com.crateo.platform.core.persistence.PoolProperties;
import com.crateo.platform.core.tenant.TenantContext;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Query;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.mysql.MySQLContainer;

/**
 * One MySQL container for every auth repository integration test, migrated by the auth module's own Liquibase
 * changelog and mapped by the same {@code ModulePersistenceFactory} the application uses, with schema validation on,
 * so every auth entity is checked against its changeSet. Started on first use and stopped by Testcontainers when the
 * JVM exits.
 *
 * <p>Repositories are built by {@code JpaRepositoryFactory} without Spring's transaction interceptor, so tests run
 * every call inside {@code inTransaction}, in a system tenant scope like the auth services do.
 */
final class AuthDatabase {

    private static final String MYSQL_IMAGE = "mysql:8.4";
    private static final int MYSQL_PORT = 3306;
    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String DELETE_ALL_SQL_FORMAT = "DELETE FROM %s";
    private static final String MSG_NOT_FOUND_FORMAT = "No %s with id %s";
    private static final List<String> TABLES_CHILDREN_FIRST = List.of(TABLE_REFRESH_TOKEN,
            TABLE_SECURITY_AUDIT_EVENT, TABLE_MEMBERSHIP_ROLE, TABLE_MEMBERSHIP, TABLE_APP_USER);

    private static final MySQLContainer MYSQL = new MySQLContainer(MYSQL_IMAGE);
    private static final AuthDatabase INSTANCE = start();

    private final HikariDataSource dataSource;
    private final EntityManager entityManager;
    private final TransactionTemplate transaction;
    private final JpaRepositoryFactory repositoryFactory;

    /**
     * Wires the auth persistence over the running container.
     *
     * @param dataSource           the auth pool
     * @param entityManagerFactory the auth {@code EntityManagerFactory}
     */
    private AuthDatabase(HikariDataSource dataSource, EntityManagerFactory entityManagerFactory) {
        JpaTransactionManager transactionManager = new JpaTransactionManager(entityManagerFactory);
        this.dataSource = dataSource;
        this.entityManager = SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
        this.transaction = new TransactionTemplate(transactionManager);
        this.repositoryFactory = new JpaRepositoryFactory(entityManager);
    }

    /**
     * Returns the shared database, starting it on first use.
     *
     * @return the database
     */
    static AuthDatabase get() {
        return INSTANCE;
    }

    /**
     * Starts the container, runs the auth changelog and builds the validated {@code EntityManagerFactory}.
     *
     * @return the database
     */
    private static AuthDatabase start() {
        MYSQL.start();
        ModulePersistenceFactory modulePersistenceFactory = new ModulePersistenceFactory(new CrateoDatabaseProperties(
                MYSQL.getHost(), MYSQL.getMappedPort(MYSQL_PORT), URL_PARAMETERS, pool(),
                Map.of(AUTH_MODULE, moduleSettings()), true));
        HikariDataSource dataSource = modulePersistenceFactory.dataSource(AUTH_MODULE);
        migrate(modulePersistenceFactory.liquibase(AUTH_MODULE, dataSource));
        LocalContainerEntityManagerFactoryBean entityManagerFactory =
                modulePersistenceFactory.entityManagerFactory(AUTH_MODULE, dataSource, AUTH_CORE_PACKAGE);
        entityManagerFactory.afterPropertiesSet();
        return new AuthDatabase(dataSource, entityManagerFactory.getObject());
    }

    /**
     * Runs {@code liquibase} now, as Spring would at startup.
     *
     * @param liquibase the auth changelog run
     */
    private static void migrate(SpringLiquibase liquibase) {
        liquibase.setResourceLoader(new DefaultResourceLoader());
        try {
            liquibase.afterPropertiesSet();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Returns the pool settings the application defaults to.
     *
     * @return the pool settings
     */
    private static PoolProperties pool() {
        return new PoolProperties(DurationStyle.detectAndParse(DEFAULT_CONNECTION_TIMEOUT),
                DurationStyle.detectAndParse(DEFAULT_IDLE_TIMEOUT), DurationStyle.detectAndParse(DEFAULT_MAX_LIFETIME),
                DurationStyle.detectAndParse(DEFAULT_LEAK_DETECTION_THRESHOLD));
    }

    /**
     * Returns the auth module's settings, using the container's own database and user.
     *
     * @return the module settings
     */
    private static ModuleDatabaseProperties moduleSettings() {
        return new ModuleDatabaseProperties(MYSQL.getDatabaseName(), MYSQL.getUsername(), MYSQL.getPassword(),
                Integer.parseInt(DEFAULT_MAX_POOL_SIZE), Integer.parseInt(DEFAULT_MIN_IDLE));
    }

    /**
     * Builds repository {@code type} over the auth persistence unit, in a system tenant scope, since resolving its
     * queries opens a session and the auth persistence unit is multi-tenant.
     *
     * @param type the repository interface
     * @param <R>  the repository type
     * @return the repository
     */
    <R> R repository(Class<R> type) {
        return TenantContext.callAsSystem(() -> repositoryFactory.getRepository(type));
    }

    /**
     * Runs {@code work} in one transaction, in a system tenant scope, and returns its result.
     *
     * @param work the work
     * @param <T>  the result type
     * @return what {@code work} returned
     */
    <T> T inTransaction(Supplier<T> work) {
        return TenantContext.callAsSystem(() -> transaction.execute(status -> work.get()));
    }

    /**
     * Persists {@code entities} in one transaction, in a system tenant scope.
     *
     * @param entities the new rows
     */
    void persist(Object... entities) {
        inTransaction(() -> {
            for (Object entity : entities) {
                entityManager.persist(entity);
            }
            return entities.length;
        });
    }

    /**
     * Loads the {@code type} row with {@code id}, for entities that have no repository; call it inside
     * {@code inTransaction}.
     *
     * @param type the entity class
     * @param id   the primary key
     * @param <E>  the entity type
     * @return the entity
     * @throws IllegalStateException when no row has {@code id}
     */
    <E> E find(Class<E> type, Object id) {
        E entity = entityManager.find(type, id);
        if (Objects.isNull(entity)) {
            throw new IllegalStateException(String.format(MSG_NOT_FOUND_FORMAT, type.getSimpleName(), id));
        }
        return entity;
    }

    /**
     * Runs the bulk JPQL {@code statement} with {@code parameters} in one transaction, for state no entity setter
     * reaches (e.g. a deactivated membership).
     *
     * @param statement  the JPQL {@code UPDATE} or {@code DELETE}
     * @param parameters the named parameters
     * @return the number of rows changed
     */
    int execute(String statement, Map<String, Object> parameters) {
        return inTransaction(() -> {
            Query query = entityManager.createQuery(statement);
            parameters.forEach(query::setParameter);
            return query.executeUpdate();
        });
    }

    /**
     * Deletes every row of the auth entity tables, children before {@code app_user}, so each test starts empty
     * whatever the previous test class left behind.
     */
    void deleteAll() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        for (String table : TABLES_CHILDREN_FIRST) {
            jdbcTemplate.update(String.format(DELETE_ALL_SQL_FORMAT, table));
        }
    }
}
