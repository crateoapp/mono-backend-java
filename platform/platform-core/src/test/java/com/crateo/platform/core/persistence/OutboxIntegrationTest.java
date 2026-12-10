package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ENTITY_PACKAGE;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.ROOT_USER;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.createModuleSchema;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.defaultPool;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.moduleSettings;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_PORT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.core.outbox.OutboxFactory;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.outbox.ProcessedEvents;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.test.containers.TestContainers;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Proves the outbox on a real MySQL, through a module built by {@code ModulePersistenceFactory} and its
 * {@code JpaTransactionManager}: the shared changelogs create both tables (and are skipped where the tables already
 * exist), an outbox row commits and rolls back with the business transaction, writes outside it are refused, and a
 * processed marker turns a redelivery into a no-op unless its transaction rolled back.
 */
@Tag(INTEGRATION)
@Testcontainers
class OutboxIntegrationTest {

    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String MODULE = "outbox";
    private static final String SCHEMA = "crateo_outbox";
    private static final String USER = "crateo_outbox";
    private static final String PASSWORD = "outbox-secret";
    private static final String PREMADE_MODULE = "premade";
    private static final String PREMADE_SCHEMA = "crateo_premade";
    private static final String PREMADE_USER = "crateo_premade";
    private static final String PREMADE_PASSWORD = "premade-secret";
    private static final String CREATE_PREMADE_OUTBOX_SQL = "CREATE TABLE crateo_premade.outbox_event (id INT)";
    private static final String CREATE_PREMADE_PROCESSED_SQL = "CREATE TABLE crateo_premade.processed_event (id INT)";
    private static final String OUTBOX_CHANGESET = "platform-outbox-001-create-outbox-event";
    private static final String PROCESSED_CHANGESET = "platform-processed-event-001-create-processed-event";
    private static final String EXECUTED = "EXECUTED";
    private static final String MARK_RAN = "MARK_RAN";
    private static final String EXEC_TYPES_SQL = "SELECT exectype FROM DATABASECHANGELOG WHERE id IN (?, ?)";
    private static final String OUTBOX_ROW_SQL = "SELECT COUNT(*) FROM outbox_event WHERE event_id = ?";
    private static final String OUTBOX_BUSINESS_SQL = "SELECT business_id FROM outbox_event WHERE event_id = ?";
    private static final String OUTBOX_TOPIC_SQL = "SELECT topic FROM outbox_event WHERE event_id = ?";
    private static final String PAYLOAD_EVENT_ID_SQL =
            "SELECT JSON_UNQUOTE(JSON_EXTRACT(payload, '$.eventId')) FROM outbox_event WHERE event_id = ?";
    private static final String TOPIC = "crateo.outbox.thing-happened.v1";
    private static final String EVENT_TYPE = "ThingHappened";
    private static final String AGGREGATE_TYPE = "Thing";
    private static final int EVENT_VERSION = 1;
    private static final long AGGREGATE_VERSION = 0L;
    private static final String CONSUMER = "outbox.thing-happened";
    private static final int ONE_ROW = 1;
    private static final int NO_ROWS = 0;

    @Container
    private static final MySQLContainer MYSQL = TestContainers.mysql();

    private static ModulePersistenceFactory modulePersistenceFactory;
    private static HikariDataSource dataSource;
    private static HikariDataSource premadeDataSource;
    private static LocalContainerEntityManagerFactoryBean entityManagerFactory;
    private static TransactionTemplate transaction;
    private static JdbcTemplate jdbc;
    private static OutboxWriter outboxWriter;
    private static ProcessedEvents processedEvents;

    /**
     * As root, creates the two modules' schemas and users, and the {@code premade} module's outbox tables; then
     * builds the {@code outbox} module's pool, changelog, {@code EntityManagerFactory}, transaction manager, writer
     * and record of processed events.
     *
     * @throws Exception when the database setup or Liquibase fails
     */
    @BeforeAll
    static void setUp() throws Exception {
        createModuleSchema(MYSQL, SCHEMA, USER, PASSWORD);
        createModuleSchema(MYSQL, PREMADE_SCHEMA, PREMADE_USER, PREMADE_PASSWORD);
        runAsRoot(CREATE_PREMADE_OUTBOX_SQL, CREATE_PREMADE_PROCESSED_SQL);
        modulePersistenceFactory = new ModulePersistenceFactory(new CrateoDatabaseProperties(MYSQL.getHost(),
                MYSQL.getMappedPort(MYSQL_PORT), URL_PARAMETERS, defaultPool(), Map.of(
                        MODULE, moduleSettings(SCHEMA, USER, PASSWORD),
                        PREMADE_MODULE, moduleSettings(PREMADE_SCHEMA, PREMADE_USER, PREMADE_PASSWORD)), false));
        dataSource = modulePersistenceFactory.dataSource(MODULE);
        premadeDataSource = modulePersistenceFactory.dataSource(PREMADE_MODULE);
        runChangelog(MODULE, dataSource);
        entityManagerFactory = modulePersistenceFactory.entityManagerFactory(MODULE, dataSource, ENTITY_PACKAGE);
        entityManagerFactory.afterPropertiesSet();
        JpaTransactionManager transactionManager =
                modulePersistenceFactory.transactionManager(entityManagerFactory.getObject());
        transactionManager.afterPropertiesSet();
        transaction = new TransactionTemplate(transactionManager);
        jdbc = new JdbcTemplate(dataSource);
        OutboxFactory outboxFactory = new OutboxFactory(JsonMapper.builder().build(), Clock.systemUTC(),
                new StaticListableBeanFactory().getBeanProvider(CurrentActor.class));
        outboxWriter = outboxFactory.outboxWriter(MODULE, dataSource);
        processedEvents = outboxFactory.processedEvents(MODULE, dataSource);
    }

    /**
     * Closes the {@code EntityManagerFactory} and the pools.
     */
    @AfterAll
    static void tearDown() {
        entityManagerFactory.destroy();
        dataSource.close();
        premadeDataSource.close();
    }

    /**
     * Verifies both shared changesets ran on the module's schema, and running the changelog again changes nothing.
     *
     * @throws Exception when Liquibase fails
     */
    @Test
    void changelogsCreateTablesOnce() throws Exception {
        runChangelog(MODULE, dataSource);

        assertThat(execTypes(dataSource)).containsExactly(EXECUTED, EXECUTED);
    }

    /**
     * Verifies both shared changesets are marked as ran, not failed, when their tables already exist.
     *
     * @throws Exception when Liquibase fails
     */
    @Test
    void existingTablesAreMarkedRan() throws Exception {
        runChangelog(PREMADE_MODULE, premadeDataSource);

        assertThat(execTypes(premadeDataSource)).containsExactly(MARK_RAN, MARK_RAN);
    }

    /**
     * Verifies a committed write leaves one row with the tenant, the topic and the envelope as valid JSON.
     */
    @Test
    void committedWriteLeavesRow() {
        TenantId tenant = TenantId.of(Ids.newId());

        UUID eventId = TenantContext.callAs(tenant, () -> transaction.execute(status ->
                outboxWriter.write(newEvent(), AGGREGATE_VERSION)));

        byte[] key = UuidBytes.toBytes(eventId);
        assertThat(jdbc.queryForObject(OUTBOX_ROW_SQL, Integer.class, key)).isEqualTo(ONE_ROW);
        assertThat(UuidBytes.fromBytes(jdbc.queryForObject(OUTBOX_BUSINESS_SQL, byte[].class, key)))
                .isEqualTo(tenant.value());
        assertThat(jdbc.queryForObject(OUTBOX_TOPIC_SQL, String.class, key)).isEqualTo(TOPIC);
        assertThat(jdbc.queryForObject(PAYLOAD_EVENT_ID_SQL, String.class, key)).isEqualTo(eventId.toString());
    }

    /**
     * Verifies a rolled-back write leaves no row: the event exists only if the business change commits.
     */
    @Test
    void rolledBackWriteLeavesNoRow() {
        UUID eventId = TenantContext.callAs(TenantId.of(Ids.newId()), () -> transaction.execute(status -> {
            UUID written = outboxWriter.write(newEvent(), AGGREGATE_VERSION);
            status.setRollbackOnly();
            return written;
        }));

        assertThat(jdbc.queryForObject(OUTBOX_ROW_SQL, Integer.class, UuidBytes.toBytes(eventId))).isEqualTo(NO_ROWS);
    }

    /**
     * Verifies a write outside any transaction is refused instead of autocommitting on its own.
     */
    @Test
    void writeOutsideTransactionIsRefused() {
        TenantId tenant = TenantId.of(Ids.newId());
        ThingHappened event = newEvent();

        assertThatThrownBy(() -> TenantContext.runAs(tenant, () -> outboxWriter.write(event, AGGREGATE_VERSION)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }

    /**
     * Verifies the first marker for an event returns {@code true} and a redelivery returns {@code false}.
     */
    @Test
    void redeliveryIsSkipped() {
        UUID eventId = Ids.newId();

        assertThat(markInTransaction(eventId)).isTrue();
        assertThat(markInTransaction(eventId)).isFalse();
    }

    /**
     * Verifies a marker whose transaction rolled back is gone, so the redelivery is processed normally.
     */
    @Test
    void rolledBackMarkerAllowsRedelivery() {
        UUID eventId = Ids.newId();

        transaction.executeWithoutResult(status -> {
            processedEvents.markProcessed(CONSUMER, eventId);
            status.setRollbackOnly();
        });

        assertThat(markInTransaction(eventId)).isTrue();
    }

    /**
     * Marks {@code eventId} as processed by this test's consumer in a new transaction of the module.
     *
     * @param eventId the event ID
     * @return what {@code markProcessed} returned
     */
    private static boolean markInTransaction(UUID eventId) {
        return Boolean.TRUE.equals(transaction.execute(status -> processedEvents.markProcessed(CONSUMER, eventId)));
    }

    /**
     * Returns a new event with a fresh aggregate ID.
     *
     * @return the event
     */
    private static ThingHappened newEvent() {
        return new ThingHappened(Ids.newId().toString());
    }

    /**
     * Runs the module's changelog on {@code moduleDataSource}.
     *
     * @param module           the module
     * @param moduleDataSource the module's pool
     * @throws Exception when Liquibase fails
     */
    private static void runChangelog(String module, HikariDataSource moduleDataSource) throws Exception {
        SpringLiquibase liquibase = modulePersistenceFactory.liquibase(module, moduleDataSource);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        liquibase.afterPropertiesSet();
    }

    /**
     * Returns how the two shared changesets were applied on {@code moduleDataSource}.
     *
     * @param moduleDataSource the module's pool
     * @return the {@code EXECTYPE} of each changeset that ran
     */
    private static List<String> execTypes(HikariDataSource moduleDataSource) {
        return new JdbcTemplate(moduleDataSource).queryForList(EXEC_TYPES_SQL, String.class, OUTBOX_CHANGESET,
                PROCESSED_CHANGESET);
    }

    /**
     * Runs {@code statements} as root on the container.
     *
     * @param statements the statements
     * @throws SQLException when a statement fails
     */
    private static void runAsRoot(String... statements) throws SQLException {
        try (Connection root = DriverManager.getConnection(MYSQL.getJdbcUrl(), ROOT_USER, MYSQL.getPassword());
             Statement statement = root.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    /**
     * A minimal event of the {@code outbox} test module.
     *
     * @param aggregateId the aggregate ID
     */
    record ThingHappened(String aggregateId) implements DomainEvent {

        @Override
        public String eventType() {
            return EVENT_TYPE;
        }

        @Override
        public int eventVersion() {
            return EVENT_VERSION;
        }

        @Override
        public String aggregateType() {
            return AGGREGATE_TYPE;
        }

        @Override
        public String topic() {
            return TOPIC;
        }
    }
}
