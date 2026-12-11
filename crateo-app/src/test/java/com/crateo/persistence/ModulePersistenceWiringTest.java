package com.crateo.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.CHANGELOG_PATH_FORMAT;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIBERNATE_SCHEMA_ACTION_VALIDATE;
import static com.crateo.platform.core.persistence.PersistenceConstants.POOL_NAME_FORMAT;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_PORT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.platform.core.outbox.ProcessedEvents;
import com.crateo.platform.core.persistence.CrateoDatabaseProperties;
import com.crateo.platform.core.persistence.ModuleDatabaseProperties;
import com.crateo.platform.core.retention.RetainedTable;
import com.crateo.platform.core.retention.RetentionJob;
import com.crateo.platform.core.retention.RetentionProperties;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.test.containers.TestContainers;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import liquibase.integration.spring.SpringLiquibase;
import org.hibernate.cfg.SchemaToolingSettings;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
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
 * fails rather than silently using one module's database, and that the retention job is scheduled and cleans every
 * module's own retained tables.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(ModulePersistenceWiringTest.ProbeConfig.class)
@Tag(INTEGRATION)
@Testcontainers
class ModulePersistenceWiringTest {

    private static final Path INIT_SCRIPT = Path.of("..", "infra", "mysql", "init", "01-crateo-schemas.sql");
    /** World-readable: MySQL's entrypoint runs init scripts as the {@code mysql} user, whatever the host file mode. */
    private static final int INIT_SCRIPT_MODE = 0644;
    private static final String INIT_SCRIPT_TARGET = "/docker-entrypoint-initdb.d/01-crateo-schemas.sql";
    private static final String DB_HOST_PROPERTY = "crateo.db.host";
    private static final String DB_PORT_PROPERTY = "crateo.db.port";
    private static final String EPHEMERAL_KEY_PROPERTY = "crateo.auth.keys.ephemeral";
    private static final String VALIDATE_SCHEMA_PROPERTY = "crateo.db.validate-schema";
    private static final String ENABLED = "true";
    private static final String FACTORY_BEAN_PREFIX = "&";
    private static final String READ_COMMITTED = "READ-COMMITTED";
    private static final String ISOLATION_SQL = "SELECT @@transaction_isolation";
    private static final String DATABASE_SQL = "SELECT DATABASE()";
    private static final String CURRENT_USER_SQL = "SELECT SUBSTRING_INDEX(CURRENT_USER(), '@', 1)";
    private static final String CHANGELOG_LOCK_SQL = "SELECT COUNT(*) FROM DATABASECHANGELOGLOCK";
    private static final String ONE_LOCK_ROW = "1";
    private static final int FIRST_COLUMN = 1;
    private static final String TABLE_EXISTS_SQL =
            "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?";
    private static final String OUTBOX_TABLE = "outbox_event";
    private static final String PROCESSED_TABLE = "processed_event";
    private static final String IDEMPOTENCY_TABLE = "idempotency_record";
    private static final String OPERATION = "wiring.probe";
    private static final String TABLE_PRESENT = "1";
    private static final String TABLE_ABSENT = "0";
    private static final String CONSUMER = "wiring.probe";
    private static final long AGGREGATE_VERSION = 0L;
    private static final List<ModuleWiring> MODULES = ModuleWiring.ALL;
    private static final Duration AN_HOUR = Duration.ofHours(1);
    private static final int ONE_ROW = 1;
    private static final String COUNT_ROWS_SQL_FORMAT = "SELECT COUNT(*) FROM %s";
    private static final String DELETE_ROWS_SQL_FORMAT = "DELETE FROM %s";
    private static final String INSERT_OUTBOX_SQL = "INSERT INTO outbox_event (event_id, business_id, aggregate_type,"
            + " aggregate_id, event_type, topic, payload, created_at) VALUES (UUID_TO_BIN(UUID()), UUID_TO_BIN(UUID()),"
            + " 'WiringProbed', 'probe-1', 'WiringProbed', 'crateo.wiring.wiring-probed.v1', '{}', ?)";
    private static final String INSERT_PROCESSED_SQL = "INSERT INTO processed_event (event_id, consumer, processed_at)"
            + " VALUES (UUID_TO_BIN(UUID()), 'wiring.probe', ?)";
    private static final String INSERT_IDEMPOTENCY_SQL = "INSERT INTO idempotency_record (business_id, operation,"
            + " idempotency_key, request_hash, response, created_at) VALUES (UUID_TO_BIN(UUID()), 'wiring.probe',"
            + " UUID(), UNHEX(SHA2('request', 256)), NULL, ?)";

    @Container
    private static final MySQLContainer MYSQL = TestContainers.mysql()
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
     * {@code application.yml}'s local defaults, which match the init script. AuthModule signs with a throwaway key.
     * Schema validation is on, so the context only starts when every module's entities match its migrated schema.
     *
     * @param registry the dynamic property registry
     */
    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add(DB_HOST_PROPERTY, MYSQL::getHost);
        registry.add(DB_PORT_PROPERTY, () -> MYSQL.getMappedPort(MYSQL_PORT));
        registry.add(EPHEMERAL_KEY_PROPERTY, () -> ENABLED);
        registry.add(VALIDATE_SCHEMA_PROPERTY, () -> ENABLED);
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
     * Verifies the module's {@code EntityManagerFactory} validated its mapping against the migrated schema, since
     * {@code crateo.db.validate-schema} is on; the context starting at all proves every entity matched.
     *
     * @param wiring the module under test
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void entityManagerFactoryValidatesSchema(ModuleWiring wiring) {
        LocalContainerEntityManagerFactoryBean factoryBean = context.getBean(
                FACTORY_BEAN_PREFIX + wiring.entityManagerFactory(), LocalContainerEntityManagerFactoryBean.class);

        assertThat(factoryBean.getJpaPropertyMap())
                .containsEntry(SchemaToolingSettings.HBM2DDL_AUTO, HIBERNATE_SCHEMA_ACTION_VALIDATE);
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
     * Verifies there is one {@code OutboxWriter} per producing module and one {@code ProcessedEvents} per consuming
     * module, and no others.
     */
    @Test
    void outboxBeansMatchProducersAndConsumers() {
        assertThat(context.getBeansOfType(OutboxWriter.class).keySet()).containsExactlyInAnyOrderElementsOf(
                MODULES.stream().map(ModuleWiring::outboxWriter).filter(Objects::nonNull).toList());
        assertThat(context.getBeansOfType(ProcessedEvents.class).keySet()).containsExactlyInAnyOrderElementsOf(
                MODULES.stream().map(ModuleWiring::processedEvents).filter(Objects::nonNull).toList());
    }

    /**
     * Verifies the module's schema has {@code outbox_event} exactly when it produces events, and
     * {@code processed_event} exactly when it consumes them.
     *
     * @param wiring the module under test
     * @throws SQLException when a query fails
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void outboxTablesMatchRole(ModuleWiring wiring) throws SQLException {
        HikariDataSource dataSource = context.getBean(wiring.dataSource(), HikariDataSource.class);

        assertThat(tableCount(dataSource, OUTBOX_TABLE))
                .isEqualTo(Objects.nonNull(wiring.outboxWriter()) ? TABLE_PRESENT : TABLE_ABSENT);
        assertThat(tableCount(dataSource, PROCESSED_TABLE))
                .isEqualTo(Objects.nonNull(wiring.processedEvents()) ? TABLE_PRESENT : TABLE_ABSENT);
    }

    /**
     * Verifies a producing module's writer joins a transaction of the module's own transaction manager: the write
     * inside it succeeds (rolled back afterwards).
     *
     * @param wiring the module under test
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void outboxWriterJoinsOwnTransaction(ModuleWiring wiring) {
        String writerName = wiring.outboxWriter();
        if (Objects.isNull(writerName)) {
            return;
        }
        OutboxWriter outboxWriter = context.getBean(writerName, OutboxWriter.class);

        UUID eventId = TenantContext.callAs(TenantId.of(Ids.newId()), () -> inRolledBackTransaction(wiring,
                () -> outboxWriter.write(new WiringProbed(wiring.module()), AGGREGATE_VERSION)));

        assertThat(eventId).isNotNull();
    }

    /**
     * Verifies a consuming module's record of processed events joins a transaction of the module's own transaction
     * manager: the first marker inside it is new (rolled back afterwards). The probe runs in the system scope, as a
     * consumer would hold a scope: a module with a tenant-scoped entity has a multi-tenant persistence unit, which
     * opens no session without one.
     *
     * @param wiring the module under test
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void processedEventsJoinsOwnTransaction(ModuleWiring wiring) {
        String processedName = wiring.processedEvents();
        if (Objects.isNull(processedName)) {
            return;
        }
        ProcessedEvents processedEvents = context.getBean(processedName, ProcessedEvents.class);

        Boolean first = TenantContext.callAsSystem(() -> inRolledBackTransaction(wiring,
                () -> processedEvents.markProcessed(CONSUMER, Ids.newId())));

        assertThat(first).isTrue();
    }

    /**
     * Verifies there is one {@code CommandIdempotency} per module that takes commands, and no others.
     */
    @Test
    void commandIdempotencyBeansMatchCommandModules() {
        assertThat(context.getBeansOfType(CommandIdempotency.class).keySet()).containsExactlyInAnyOrderElementsOf(
                MODULES.stream().map(ModuleWiring::commandIdempotency).filter(Objects::nonNull).toList());
    }

    /**
     * Verifies the module's schema has {@code idempotency_record} exactly when it takes commands.
     *
     * @param wiring the module under test
     * @throws SQLException when a query fails
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void idempotencyTableMatchesRole(ModuleWiring wiring) throws SQLException {
        HikariDataSource dataSource = context.getBean(wiring.dataSource(), HikariDataSource.class);

        assertThat(tableCount(dataSource, IDEMPOTENCY_TABLE))
                .isEqualTo(Objects.nonNull(wiring.commandIdempotency()) ? TABLE_PRESENT : TABLE_ABSENT);
    }

    /**
     * Verifies a module's command idempotency joins a transaction of the module's own transaction manager: the first
     * call inside it runs the work and returns its result (rolled back afterwards).
     *
     * @param wiring the module under test
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void commandIdempotencyJoinsOwnTransaction(ModuleWiring wiring) {
        String idempotencyName = wiring.commandIdempotency();
        if (Objects.isNull(idempotencyName)) {
            return;
        }
        CommandIdempotency commandIdempotency = context.getBean(idempotencyName, CommandIdempotency.class);
        String request = wiring.module();

        String result = TenantContext.callAs(TenantId.of(Ids.newId()), () -> inRolledBackTransaction(wiring,
                () -> commandIdempotency.call(OPERATION, IdempotencyKey.of(Ids.newId()), request, String.class,
                        () -> request)));

        assertThat(result).isEqualTo(request);
    }

    /**
     * Verifies the retention job is scheduled on {@code crateo.retention.cron} by {@code CronJobRegistry}.
     */
    @Test
    void retentionJobIsScheduled() {
        String cron = context.getBean(RetentionProperties.class).cron();

        assertThat(context.getBeansOfType(ScheduledTaskHolder.class).values().stream()
                .flatMap(holder -> holder.getScheduledTasks().stream())
                .map(ScheduledTask::getTask)
                .filter(CronTask.class::isInstance)
                .map(task -> ((CronTask) task).getExpression()))
                .contains(cron);
    }

    /**
     * Verifies one run of the application's retention job cleans every module's own retained tables: in each table a
     * module has, the expired row goes and the recent one stays. Proves the job found every module's components and
     * grouped them onto the right pools. Empties the tables afterwards.
     */
    @Test
    void retentionJobCleansEveryModulesTables() {
        RetentionProperties retention = context.getBean(RetentionProperties.class);
        Instant now = context.getBean(Clock.class).instant();
        List<RetainedRow> rows = MODULES.stream().flatMap(wiring -> retainedRows(wiring).stream()).toList();
        try {
            rows.forEach(row -> row.insert(now, retention));

            context.getBean(RetentionJob.class).run();

            assertThat(rows).allSatisfy(row -> assertThat(row.remaining()).as(row.toString()).isEqualTo(ONE_ROW));
        } finally {
            rows.forEach(RetainedRow::empty);
        }
    }

    /**
     * Returns the retained tables {@code wiring}'s module has, each on the module's pool.
     *
     * @param wiring the module
     * @return its tables
     */
    private List<RetainedRow> retainedRows(ModuleWiring wiring) {
        JdbcTemplate jdbc = new JdbcTemplate(context.getBean(wiring.dataSource(), HikariDataSource.class));
        List<RetainedRow> rows = new ArrayList<>();
        if (Objects.nonNull(wiring.outboxWriter())) {
            rows.add(new RetainedRow(wiring.module(), RetainedTable.OUTBOX_EVENT, jdbc, INSERT_OUTBOX_SQL));
        }
        if (Objects.nonNull(wiring.processedEvents())) {
            rows.add(new RetainedRow(wiring.module(), RetainedTable.PROCESSED_EVENT, jdbc, INSERT_PROCESSED_SQL));
        }
        if (Objects.nonNull(wiring.commandIdempotency())) {
            rows.add(new RetainedRow(wiring.module(), RetainedTable.IDEMPOTENCY_RECORD, jdbc,
                    INSERT_IDEMPOTENCY_SQL));
        }
        return rows;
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
     * Returns the number of tables named {@code table} in the pool's schema.
     *
     * @param dataSource the module's pool
     * @param table      the table name
     * @return {@code 1} when the table exists, {@code 0} otherwise, as text
     * @throws SQLException when the query fails
     */
    private static String tableCount(HikariDataSource dataSource, String table) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(TABLE_EXISTS_SQL)) {
            statement.setString(FIRST_COLUMN, table);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getString(FIRST_COLUMN);
            }
        }
    }

    /**
     * Runs {@code work} in a transaction of the module's own transaction manager that always rolls back, so the
     * probes leave no rows behind.
     *
     * @param wiring the module
     * @param work   the work
     * @param <T>    the result type
     * @return what {@code work} returned
     */
    private <T> T inRolledBackTransaction(ModuleWiring wiring, Supplier<T> work) {
        JpaTransactionManager transactionManager =
                context.getBean(wiring.transactionManager(), JpaTransactionManager.class);
        return new TransactionTemplate(transactionManager).execute(status -> {
            status.setRollbackOnly();
            return work.get();
        });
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

    /**
     * One retained table of one module, with the insert that writes a row at a given time.
     *
     * @param module    the module
     * @param table     the table
     * @param jdbc      runs statements on the module's pool, each committed on its own
     * @param insertSql the table's insert, taking the row's time
     */
    record RetainedRow(String module, RetainedTable table, JdbcTemplate jdbc, String insertSql) {

        /**
         * Inserts an expired row, an hour past the table's retention, and a recent one, an hour old.
         *
         * @param now       the job's clock reading
         * @param retention the bound retention settings
         */
        void insert(Instant now, RetentionProperties retention) {
            jdbc.update(insertSql, utc(now.minus(retention.retentionOf(table)).minus(AN_HOUR)));
            jdbc.update(insertSql, utc(now.minus(AN_HOUR)));
        }

        /**
         * Returns how many rows the table has.
         *
         * @return the count
         */
        int remaining() {
            return Objects.requireNonNull(
                    jdbc.queryForObject(String.format(COUNT_ROWS_SQL_FORMAT, table.tableName()), Integer.class));
        }

        /**
         * Deletes every row, so no other test sees them.
         */
        void empty() {
            jdbc.update(String.format(DELETE_ROWS_SQL_FORMAT, table.tableName()));
        }

        /**
         * Converts {@code instant} to the UTC wall-clock time stored in {@code DATETIME(6)}.
         *
         * @param instant the instant
         * @return the UTC time
         */
        private static LocalDateTime utc(Instant instant) {
            return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
        }
    }

    /**
     * A minimal event, written by each producing module's writer.
     *
     * @param module the producing module, used to build the topic
     */
    record WiringProbed(String module) implements DomainEvent {

        private static final String EVENT_TYPE = "WiringProbed";
        private static final String TOPIC_FORMAT = "crateo.%s.wiring-probed.v1";
        private static final int VERSION = 1;

        @Override
        public String eventType() {
            return EVENT_TYPE;
        }

        @Override
        public int eventVersion() {
            return VERSION;
        }

        @Override
        public String aggregateType() {
            return EVENT_TYPE;
        }

        @Override
        public String aggregateId() {
            return module;
        }

        @Override
        public String topic() {
            return String.format(TOPIC_FORMAT, module);
        }
    }
}
