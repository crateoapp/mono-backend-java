package com.crateo.platform.test.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_CONNECTION_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_IDLE_TIMEOUT;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_LEAK_DETECTION_THRESHOLD;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_LIFETIME;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MAX_POOL_SIZE;
import static com.crateo.platform.core.persistence.PersistenceConstants.DEFAULT_MIN_IDLE;
import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_PORT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.CrateoDatabaseProperties;
import com.crateo.platform.core.persistence.ModuleDatabaseProperties;
import com.crateo.platform.core.persistence.ModulePersistenceFactory;
import com.crateo.platform.core.persistence.PoolProperties;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.test.containers.TestContainers;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Query;
import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.dao.support.PersistenceExceptionTranslationInterceptor;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.testcontainers.mysql.MySQLContainer;

/**
 * One module's persistence on its own MySQL container, for that module's repository integration tests: migrated by
 * the module's own Liquibase changelog and mapped by the same {@code ModulePersistenceFactory} the application uses,
 * with schema validation on, so every entity is checked against its changeSet.
 *
 * <p>Start one per module and test JVM ({@code start}, held in a static field); Testcontainers stops the container
 * when the JVM exits. Repositories are built by {@code JpaRepositoryFactory} with Spring's exception translation but
 * without its transaction interceptor, so tests run every call inside {@code inTransaction}, in a system tenant scope
 * like module services that work across businesses do.
 *
 * <p>Constraints on the public methods are documentation only: this class is never a Spring bean, so {@code start}
 * keeps explicit checks.
 */
public final class ModuleDatabase {

    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String MSG_NOT_FOUND_FORMAT = "No %s with id %s";
    private static final String MSG_NO_ENTITIES_FORMAT = "No entities to empty for module %s";
    private static final String MSG_NULL_RESULT = "inTransaction work returned null";
    private static final String FIELD_MODULE = "module";
    private static final String FIELD_ENTITY_PACKAGE = "entityPackage";

    private final EntityManager entityManager;
    private final JpaTransactionManager transactionManager;
    private final TransactionTemplate transaction;
    private final JpaRepositoryFactory repositoryFactory;
    private final List<Class<?>> entitiesChildrenFirst;

    /**
     * Wires the module's persistence over its running container. Repositories translate exceptions through the
     * factory's dialect, as Spring Data's repository proxies do in the application.
     *
     * @param factoryBean           the module's started {@code EntityManagerFactory} bean
     * @param entitiesChildrenFirst the entities {@code deleteAll} empties, in that order
     */
    private ModuleDatabase(LocalContainerEntityManagerFactoryBean factoryBean, List<Class<?>> entitiesChildrenFirst) {
        EntityManagerFactory entityManagerFactory = Objects.requireNonNull(factoryBean.getObject());
        this.entityManager = SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
        this.transactionManager = new JpaTransactionManager(entityManagerFactory);
        this.transaction = new TransactionTemplate(transactionManager);
        this.repositoryFactory = new JpaRepositoryFactory(entityManager);
        this.repositoryFactory.addRepositoryProxyPostProcessor((proxyFactory, repositoryInformation) ->
                proxyFactory.addAdvice(new PersistenceExceptionTranslationInterceptor(factoryBean)));
        this.entitiesChildrenFirst = List.copyOf(entitiesChildrenFirst);
    }

    /**
     * Checks the arguments, starts a MySQL container, runs {@code module}'s changelog on it and builds the module's
     * {@code EntityManagerFactory} over {@code entityPackage} with schema validation on.
     *
     * @param module                the module name, as in {@code crateo.db.modules} (e.g. {@code auth})
     * @param entityPackage         the package scanned for the module's entities
     * @param entitiesChildrenFirst every entity of the module, children before the entities they reference
     * @return the running database
     * @throws com.crateo.platform.contracts.error.CrateoException when {@code module} or {@code entityPackage} is blank
     * @throws IllegalArgumentException when {@code entitiesChildrenFirst} is empty
     */
    public static ModuleDatabase start(@NotBlank String module, @NotBlank String entityPackage,
                                       @NotEmpty List<Class<?>> entitiesChildrenFirst) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNotBlank(entityPackage, FIELD_ENTITY_PACKAGE);
        if (CollectionUtils.isEmpty(entitiesChildrenFirst)) {
            throw new IllegalArgumentException(String.format(MSG_NO_ENTITIES_FORMAT, module));
        }
        MySQLContainer mysql = TestContainers.mysql();
        mysql.start();
        ModulePersistenceFactory modulePersistenceFactory = new ModulePersistenceFactory(new CrateoDatabaseProperties(
                mysql.getHost(), mysql.getMappedPort(MYSQL_PORT), URL_PARAMETERS, pool(),
                Map.of(module, moduleSettings(mysql)), true));
        HikariDataSource dataSource = modulePersistenceFactory.dataSource(module);
        migrate(modulePersistenceFactory.liquibase(module, dataSource));
        LocalContainerEntityManagerFactoryBean entityManagerFactory =
                modulePersistenceFactory.entityManagerFactory(module, dataSource, entityPackage);
        entityManagerFactory.afterPropertiesSet();
        return new ModuleDatabase(entityManagerFactory, entitiesChildrenFirst);
    }

    /**
     * Runs {@code liquibase} now, as Spring would at startup.
     *
     * @param liquibase the module's changelog run
     * @throws IllegalStateException when a changeSet fails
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
     * Returns the module's settings, using {@code mysql}'s own database and user.
     *
     * @param mysql the running container
     * @return the module settings
     */
    private static ModuleDatabaseProperties moduleSettings(MySQLContainer mysql) {
        return new ModuleDatabaseProperties(mysql.getDatabaseName(), mysql.getUsername(), mysql.getPassword(),
                Integer.parseInt(DEFAULT_MAX_POOL_SIZE), Integer.parseInt(DEFAULT_MIN_IDLE));
    }

    /**
     * Builds repository {@code type} over the module's persistence unit, in a system tenant scope, since resolving
     * its queries opens a session and the persistence unit is multi-tenant.
     *
     * @param type the repository interface
     * @param <R>  the repository type
     * @return the repository
     */
    public <R> R repository(@NotNull Class<R> type) {
        return TenantContext.callAsSystem(() -> repositoryFactory.getRepository(type));
    }

    /**
     * Returns the transaction manager {@code inTransaction} uses, for code under test that opens its own transactions.
     *
     * @return the module's transaction manager
     */
    public PlatformTransactionManager transactionManager() {
        return transactionManager;
    }

    /**
     * Runs {@code work} in one transaction, in a system tenant scope, and returns its result.
     *
     * @param work the work
     * @param <T>  the result type
     * @return what {@code work} returned
     * @throws NullPointerException when {@code work} returns null
     */
    public <T> T inTransaction(@NotNull Supplier<T> work) {
        return TenantContext.callAsSystem(() -> Objects.requireNonNull(transaction.execute(status -> work.get()),
                MSG_NULL_RESULT));
    }

    /**
     * Same as {@code inTransaction(Supplier)}, but in {@code tenant}'s scope instead of the system scope, so Hibernate
     * filters every query on a tenant-scoped entity to that business and refuses to insert one for another.
     *
     * @param tenant the business to scope to
     * @param work   the work
     * @param <T>    the result type
     * @return what {@code work} returned
     * @throws NullPointerException when {@code work} returns null
     */
    public <T> T inTransaction(@NotNull TenantId tenant, @NotNull Supplier<T> work) {
        return TenantContext.callAs(tenant, () -> Objects.requireNonNull(transaction.execute(status -> work.get()),
                MSG_NULL_RESULT));
    }

    /**
     * Persists {@code entities} in one transaction, in a system tenant scope.
     *
     * @param entities the new rows
     */
    public void persist(@NotNull Object... entities) {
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
    public <E> E find(@NotNull Class<E> type, @NotNull Object id) {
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
     */
    public void execute(@NotBlank String statement, @NotNull Map<String, Object> parameters) {
        inTransaction(() -> {
            Query query = entityManager.createQuery(statement);
            parameters.forEach(query::setParameter);
            return query.executeUpdate();
        });
    }

    /**
     * Deletes every row of the module's entities in the order {@code start} was given, in one transaction and a
     * system tenant scope (so across every business), so each test starts empty whatever the previous test class left
     * behind. Uses Criteria bulk deletes, so no SQL is built from strings.
     */
    public void deleteAll() {
        inTransaction(() -> {
            entitiesChildrenFirst.forEach(this::deleteAllOf);
            return entitiesChildrenFirst.size();
        });
    }

    /**
     * Deletes every {@code type} row with one bulk Criteria delete; call it inside {@code inTransaction}.
     *
     * @param type the entity class
     * @param <E>  the entity type
     */
    private <E> void deleteAllOf(Class<E> type) {
        CriteriaDelete<E> delete = entityManager.getCriteriaBuilder().createCriteriaDelete(type);
        delete.from(type);
        entityManager.createQuery(delete).executeUpdate();
    }
}
