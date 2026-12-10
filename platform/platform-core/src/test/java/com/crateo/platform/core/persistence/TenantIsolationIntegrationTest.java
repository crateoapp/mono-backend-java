package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceTestFixtures.createModuleSchema;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.defaultPool;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.moduleSettings;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_PORT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.tenantentity.TenantNote;
import com.crateo.platform.core.persistence.tenantentity.TenantNoteRepo;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.test.containers.TestContainers;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import liquibase.integration.spring.SpringLiquibase;
import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.hibernate.HibernateException;
import org.hibernate.PropertyValueException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactoryBean;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Proves tenant isolation through a module built by {@code ModulePersistenceFactory}, on a real MySQL, with an entity
 * whose {@code business_id} is Hibernate's {@code @TenantId}: Hibernate stamps the current tenant on save, each tenant
 * reads only its own rows, a session outside any {@code TenantContext} scope is refused, saving another tenant's row
 * fails, and a system scope reads every tenant and keeps an explicitly set {@code business_id}.
 *
 * <p>Every test uses fresh tenant IDs, so the tests never see each other's rows.
 */
@Tag(INTEGRATION)
@Testcontainers
class TenantIsolationIntegrationTest {

    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String MODULE = "tenancy";
    private static final String SCHEMA = "crateo_tenancy";
    private static final String USER = "crateo_tenancy";
    private static final String PASSWORD = "tenancy-secret";
    private static final String ENTITY_PACKAGE = "com.crateo.platform.core.persistence.tenantentity";
    private static final String STORED_BUSINESS_SQL = "SELECT business_id FROM tenant_note WHERE id = ?";
    private static final String ALL_NOTES_JPQL = "SELECT n FROM TenantNote n";
    private static final int FIRST = 1;
    /** Hibernate's message when a session over {@code @TenantId} entities has no tenant. */
    private static final String HIBERNATE_NO_TENANT = "no tenant identifier specified";

    @Container
    private static final MySQLContainer MYSQL = TestContainers.mysql();

    private static HikariDataSource dataSource;
    private static LocalContainerEntityManagerFactoryBean entityManagerFactory;
    private static JpaTransactionManager transactionManager;
    private static TransactionTemplate transaction;

    /**
     * As root, creates the module's schema and user; then builds its pool, runs its changelog and starts its
     * {@code EntityManagerFactory} and transaction manager through {@code ModulePersistenceFactory}.
     *
     * @throws Exception when the database setup or Liquibase fails
     */
    @BeforeAll
    static void setUp() throws Exception {
        createModuleSchema(MYSQL, SCHEMA, USER, PASSWORD);
        ModulePersistenceFactory modulePersistenceFactory = new ModulePersistenceFactory(new CrateoDatabaseProperties(
                MYSQL.getHost(), MYSQL.getMappedPort(MYSQL_PORT), URL_PARAMETERS, defaultPool(),
                Map.of(MODULE, moduleSettings(SCHEMA, USER, PASSWORD)), false));
        dataSource = modulePersistenceFactory.dataSource(MODULE);
        SpringLiquibase liquibase = modulePersistenceFactory.liquibase(MODULE, dataSource);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        liquibase.afterPropertiesSet();
        entityManagerFactory = modulePersistenceFactory.entityManagerFactory(MODULE, dataSource, ENTITY_PACKAGE);
        entityManagerFactory.afterPropertiesSet();
        transactionManager = modulePersistenceFactory.transactionManager(entityManagerFactory.getObject());
        transactionManager.afterPropertiesSet();
        transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Closes the {@code EntityManagerFactory} and the pool.
     */
    @AfterAll
    static void tearDown() {
        entityManagerFactory.destroy();
        dataSource.close();
    }

    /**
     * Verifies a note saved without a {@code businessId} gets the current tenant's ID in {@code business_id}.
     *
     * @throws SQLException when reading the row fails
     */
    @Test
    void saveStampsCurrentTenant() throws SQLException {
        TenantId tenant = newTenant();
        UUID noteId = Ids.newId();

        TenantContext.runAs(tenant, () -> inTransaction(entityManager -> save(entityManager, new TenantNote(noteId))));

        assertThat(storedBusinessId(noteId)).isEqualTo(tenant.value());
    }

    /**
     * Verifies each tenant reads only its own notes.
     */
    @Test
    void eachTenantReadsOnlyItsOwnRows() {
        TenantId tenantA = newTenant();
        TenantId tenantB = newTenant();
        UUID noteA = saveAs(tenantA);
        UUID noteB = saveAs(tenantB);

        assertThat(noteIdsAs(tenantA)).contains(noteA).doesNotContain(noteB);
        assertThat(noteIdsAs(tenantB)).contains(noteB).doesNotContain(noteA);
    }

    /**
     * Verifies a session opened outside any {@code TenantContext} scope is refused by Hibernate for having no tenant.
     */
    @Test
    void sessionOutsideScopeIsRefused() {
        assertThatThrownBy(() -> inTransaction(TenantIsolationIntegrationTest::noteIds))
                .satisfies(failure -> assertThat(ExceptionUtils.getThrowableList(failure))
                        .anyMatch(cause -> cause instanceof HibernateException
                                && Strings.CS.contains(cause.getMessage(), HIBERNATE_NO_TENANT)));
    }

    /**
     * Verifies saving a note that names another tenant fails, so code cannot write into another business.
     */
    @Test
    void savingAnotherTenantsRowFails() {
        TenantId tenantA = newTenant();
        TenantId tenantB = newTenant();
        TenantNote foreign = new TenantNote(Ids.newId(), tenantB.value());

        assertThatThrownBy(() -> TenantContext.runAs(tenantA, () -> inTransaction(entityManager ->
                save(entityManager, foreign))))
                .satisfies(failure -> assertThat(ExceptionUtils.getThrowableList(failure))
                        .anyMatch(PropertyValueException.class::isInstance));
    }

    /**
     * Verifies a system scope reads every tenant's notes.
     */
    @Test
    void systemScopeReadsEveryTenant() {
        UUID noteA = saveAs(newTenant());
        UUID noteB = saveAs(newTenant());

        List<UUID> seen = TenantContext.callAsSystem(() -> inTransaction(TenantIsolationIntegrationTest::noteIds));

        assertThat(seen).contains(noteA, noteB);
    }

    /**
     * Verifies a note saved in a system scope keeps the {@code businessId} the code set.
     *
     * @throws SQLException when reading the row fails
     */
    @Test
    void systemScopeKeepsExplicitBusinessId() throws SQLException {
        TenantId tenant = newTenant();
        UUID noteId = Ids.newId();

        TenantContext.runAsSystem(() -> inTransaction(entityManager ->
                save(entityManager, new TenantNote(noteId, tenant.value()))));

        assertThat(storedBusinessId(noteId)).isEqualTo(tenant.value());
    }

    /**
     * Verifies Spring Data's own factory bean cannot build a repository with an {@code @Query} method outside a
     * tenant scope: resolving the query opens a session, which Hibernate refuses.
     */
    @Test
    void plainRepositoryFactoryFailsOutsideScope() {
        JpaRepositoryFactoryBean<TenantNoteRepo, TenantNote, UUID> factoryBean =
                new JpaRepositoryFactoryBean<>(TenantNoteRepo.class);

        assertThatThrownBy(() -> build(factoryBean))
                .satisfies(failure -> assertThat(ExceptionUtils.getThrowableList(failure))
                        .anyMatch(cause -> cause instanceof HibernateException
                                && Strings.CS.contains(cause.getMessage(), HIBERNATE_NO_TENANT)));
    }

    /**
     * Verifies {@code SystemScopedJpaRepositoryFactoryBean} builds the same repository outside a tenant scope, leaves
     * no scope behind, and the repository's queries still see only the caller's tenant.
     */
    @Test
    void systemScopedRepositoryFactoryBuildsAndKeepsTenantFilter() {
        SystemScopedJpaRepositoryFactoryBean<TenantNoteRepo, TenantNote, UUID> factoryBean =
                new SystemScopedJpaRepositoryFactoryBean<>(TenantNoteRepo.class);
        TenantId tenantA = newTenant();
        UUID noteA = saveAs(tenantA);
        UUID noteB = saveAs(newTenant());

        TenantNoteRepo tenantNoteRepo = build(factoryBean);
        List<UUID> visible = TenantContext.callAs(tenantA,
                () -> inTransaction(entityManager -> tenantNoteRepo.findVisibleIds(List.of(noteA, noteB))));

        assertThat(TenantContext.currentIfPresent()).isEmpty();
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(visible).containsExactly(noteA);
    }

    /**
     * Wires {@code factoryBean} to the module's {@code EntityManagerFactory}, as Spring would, and builds the
     * repository.
     *
     * @param factoryBean the factory bean
     * @return the repository
     */
    private static TenantNoteRepo build(JpaRepositoryFactoryBean<TenantNoteRepo, TenantNote, UUID> factoryBean) {
        factoryBean.setEntityManager(SharedEntityManagerCreator.createSharedEntityManager(
                entityManagerFactory.getObject()));
        factoryBean.setBeanClassLoader(TenantIsolationIntegrationTest.class.getClassLoader());
        factoryBean.afterPropertiesSet();
        return factoryBean.getObject();
    }

    /**
     * Returns a new tenant, so no other test's rows belong to it.
     *
     * @return the tenant
     */
    private static TenantId newTenant() {
        return TenantId.of(Ids.newId());
    }

    /**
     * Saves a new note as {@code tenant}.
     *
     * @param tenant the tenant
     * @return the note's ID
     */
    private static UUID saveAs(TenantId tenant) {
        UUID noteId = Ids.newId();
        TenantContext.runAs(tenant, () -> inTransaction(entityManager -> save(entityManager, new TenantNote(noteId))));
        return noteId;
    }

    /**
     * Returns the IDs of every note {@code tenant} can read.
     *
     * @param tenant the tenant
     * @return the note IDs
     */
    private static List<UUID> noteIdsAs(TenantId tenant) {
        return TenantContext.callAs(tenant, () -> inTransaction(TenantIsolationIntegrationTest::noteIds));
    }

    /**
     * Returns the IDs of every note the current session can read.
     *
     * @param entityManager the transaction's entity manager
     * @return the note IDs
     */
    private static List<UUID> noteIds(EntityManager entityManager) {
        return entityManager.createQuery(ALL_NOTES_JPQL, TenantNote.class).getResultList().stream()
                .map(TenantNote::getId)
                .toList();
    }

    /**
     * Saves {@code note} and flushes, so Hibernate's tenant checks run inside the transaction.
     *
     * @param entityManager the transaction's entity manager
     * @param note          the note
     * @return the note's ID
     */
    private static UUID save(EntityManager entityManager, TenantNote note) {
        entityManager.persist(note);
        entityManager.flush();
        return note.getId();
    }

    /**
     * Runs {@code work} in a new module transaction, with the entity manager bound to it.
     *
     * @param work the work
     * @param <T>  the result type
     * @return what {@code work} returned
     */
    private static <T> T inTransaction(Function<EntityManager, T> work) {
        return transaction.execute(status -> work.apply(EntityManagerFactoryUtils.getTransactionalEntityManager(
                transactionManager.getEntityManagerFactory())));
    }

    /**
     * Reads the stored {@code business_id} of a note straight from the table, bypassing Hibernate.
     *
     * @param noteId the note's ID
     * @return the stored business ID
     * @throws SQLException when the query fails
     */
    private static UUID storedBusinessId(UUID noteId) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(STORED_BUSINESS_SQL)) {
            statement.setBytes(FIRST, UuidBytes.toBytes(noteId));
            try (ResultSet row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
                return UuidBytes.fromBytes(row.getBytes(FIRST));
            }
        }
    }
}
