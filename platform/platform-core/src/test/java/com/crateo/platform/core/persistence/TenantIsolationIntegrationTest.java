package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.CoreTestConstants.INTEGRATION;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.defaultPool;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.moduleSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.tenantentity.TenantNote;
import com.crateo.platform.core.tenant.TenantContext;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import java.nio.ByteBuffer;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import liquibase.integration.spring.SpringLiquibase;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.hibernate.HibernateException;
import org.hibernate.PropertyValueException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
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

    private static final String MYSQL_IMAGE = "mysql:8.4";
    private static final String ROOT_USER = "root";
    private static final int MYSQL_PORT = 3306;
    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String MODULE = "tenancy";
    private static final String SCHEMA = "crateo_tenancy";
    private static final String USER = "crateo_tenancy";
    private static final String PASSWORD = "tenancy-secret";
    private static final String ENTITY_PACKAGE = "com.crateo.platform.core.persistence.tenantentity";
    private static final String CREATE_SCHEMA_SQL = "CREATE DATABASE %s";
    private static final String CREATE_USER_SQL = "CREATE USER '%s'@'%%' IDENTIFIED BY '%s'";
    private static final String GRANT_SQL = "GRANT ALL PRIVILEGES ON %s.* TO '%s'@'%%'";
    private static final String STORED_BUSINESS_SQL = "SELECT business_id FROM tenant_note WHERE id = ?";
    private static final String ALL_NOTES_JPQL = "SELECT n FROM TenantNote n";
    private static final int FIRST = 1;
    private static final int UUID_BYTES = 16;
    /** Hibernate's message when a session over {@code @TenantId} entities has no tenant. */
    private static final String HIBERNATE_NO_TENANT = "no tenant identifier specified";

    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer(MYSQL_IMAGE);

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
        createModuleSchema();
        ModulePersistenceFactory factory = new ModulePersistenceFactory(new CrateoDatabaseProperties(MYSQL.getHost(),
                MYSQL.getMappedPort(MYSQL_PORT), URL_PARAMETERS, defaultPool(),
                Map.of(MODULE, moduleSettings(SCHEMA, USER, PASSWORD))));
        dataSource = factory.dataSource(MODULE);
        SpringLiquibase liquibase = factory.liquibase(MODULE, dataSource);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        liquibase.afterPropertiesSet();
        entityManagerFactory = factory.entityManagerFactory(MODULE, dataSource, ENTITY_PACKAGE);
        entityManagerFactory.afterPropertiesSet();
        transactionManager = factory.transactionManager(entityManagerFactory.getObject());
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
                                && StringUtils.contains(cause.getMessage(), HIBERNATE_NO_TENANT)));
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
            statement.setBytes(FIRST, toBytes(noteId));
            try (ResultSet row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
                return fromBytes(row.getBytes(FIRST));
            }
        }
    }

    /**
     * Returns the 16 bytes {@code BINARY(16)} stores for {@code id}.
     *
     * @param id the UUID
     * @return its bytes, most significant first
     */
    private static byte[] toBytes(UUID id) {
        return ByteBuffer.allocate(UUID_BYTES)
                .putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits())
                .array();
    }

    /**
     * Returns the UUID stored as {@code bytes} in a {@code BINARY(16)} column.
     *
     * @param bytes the 16 bytes, most significant first
     * @return the UUID
     */
    private static UUID fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }

    /**
     * As root, creates the module's schema and a user granted that schema only.
     *
     * @throws SQLException when a statement fails
     */
    private static void createModuleSchema() throws SQLException {
        try (Connection root = DriverManager.getConnection(MYSQL.getJdbcUrl(), ROOT_USER, MYSQL.getPassword());
             Statement statement = root.createStatement()) {
            statement.execute(String.format(CREATE_SCHEMA_SQL, SCHEMA));
            statement.execute(String.format(CREATE_USER_SQL, USER, PASSWORD));
            statement.execute(String.format(GRANT_SQL, SCHEMA, USER));
        }
    }
}
