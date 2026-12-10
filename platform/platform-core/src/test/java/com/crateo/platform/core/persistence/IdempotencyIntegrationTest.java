package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.MSG_IDEMPOTENCY_RESPONSE_MISSING;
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
import static org.awaitility.Awaitility.await;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.idempotency.IdempotencyFactory;
import com.crateo.platform.core.idempotency.RequestHasher;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.test.containers.TestContainers;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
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
 * Proves command idempotency on a real MySQL, through a module built by {@code ModulePersistenceFactory} and its
 * {@code JpaTransactionManager}: the shared changelog creates the table (and is skipped where it already exists); a
 * repeat returns the first result without running the work; a reused key with a different request is rejected; keys
 * are separate per tenant and operation; a failed or rolled-back first call leaves nothing behind; and two concurrent
 * calls with one key run the work exactly once.
 *
 * <p>Every test uses fresh tenants and keys, so the tests never see each other's records.
 */
@Tag(INTEGRATION)
@Testcontainers
class IdempotencyIntegrationTest {

    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String MODULE = "commands";
    private static final String SCHEMA = "crateo_commands";
    private static final String USER = "crateo_commands";
    private static final String PASSWORD = "commands-secret";
    private static final String PREMADE_MODULE = "precommands";
    private static final String PREMADE_SCHEMA = "crateo_precommands";
    private static final String PREMADE_USER = "crateo_precommands";
    private static final String PREMADE_PASSWORD = "precommands-secret";
    private static final String CREATE_PREMADE_TABLE_SQL =
            "CREATE TABLE crateo_precommands.idempotency_record (id INT)";
    private static final String CHANGESET = "platform-idempotency-001-create-idempotency-record";
    private static final String EXECUTED = "EXECUTED";
    private static final String MARK_RAN = "MARK_RAN";
    private static final String EXEC_TYPE_SQL = "SELECT exectype FROM DATABASECHANGELOG WHERE id = ?";
    private static final String RESPONSE_SQL = "SELECT response FROM idempotency_record "
            + "WHERE business_id = ? AND operation = ? AND idempotency_key = ?";
    private static final String CLAIM_WITHOUT_RESPONSE_SQL = "INSERT INTO idempotency_record "
            + "(business_id, operation, idempotency_key, request_hash, created_at) VALUES (?, ?, ?, ?, ?)";
    private static final String LOCK_WAITS_SQL =
            "SELECT COUNT(*) FROM information_schema.INNODB_TRX WHERE trx_state = 'LOCK WAIT'";
    private static final String OPERATION = "commands.issue-stock";
    private static final String OTHER_OPERATION = "commands.reserve-stock";
    private static final String LOCATION = "lagos-main";
    private static final String PRODUCT = "rice-50kg";
    private static final long QUANTITY = 12L;
    private static final long OTHER_QUANTITY = 3L;
    private static final String JSON_NULL = "null";
    private static final String WORK_FAILED = "work failed";
    private static final Duration LOCK_WAIT_TIMEOUT = Duration.ofSeconds(10);
    private static final long RESULT_TIMEOUT_SECONDS = 30L;
    private static final int THREADS = 2;
    private static final int FIRST_COLUMN = 1;
    private static final int NEVER = 0;
    private static final int ONCE = 1;
    private static final int TWICE = 2;
    private static final int THRICE = 3;

    @Container
    private static final MySQLContainer MYSQL = TestContainers.mysql();

    private static ModulePersistenceFactory modulePersistenceFactory;
    private static HikariDataSource dataSource;
    private static HikariDataSource premadeDataSource;
    private static LocalContainerEntityManagerFactoryBean entityManagerFactory;
    private static TransactionTemplate transaction;
    private static JdbcTemplate jdbc;
    private static JsonMapper jsonMapper;
    private static RequestHasher requestHasher;
    private static CommandIdempotency commandIdempotency;

    private final AtomicInteger runs = new AtomicInteger();

    /**
     * As root, creates the two modules' schemas and users, and the {@code precommands} module's table; then builds the
     * {@code commands} module's pool, changelog, {@code EntityManagerFactory}, transaction manager and command
     * idempotency.
     *
     * @throws Exception when the database setup or Liquibase fails
     */
    @BeforeAll
    static void setUp() throws Exception {
        createModuleSchema(MYSQL, SCHEMA, USER, PASSWORD);
        createModuleSchema(MYSQL, PREMADE_SCHEMA, PREMADE_USER, PREMADE_PASSWORD);
        runAsRoot(CREATE_PREMADE_TABLE_SQL);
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
        jsonMapper = JsonMapper.builder().build();
        requestHasher = new RequestHasher(jsonMapper);
        commandIdempotency = new IdempotencyFactory(jsonMapper, requestHasher, Clock.systemUTC())
                .commandIdempotency(MODULE, dataSource);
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
     * Verifies the shared changeset ran on the module's schema, and running the changelog again changes nothing.
     *
     * @throws Exception when Liquibase fails
     */
    @Test
    void changelogCreatesTableOnce() throws Exception {
        runChangelog(MODULE, dataSource);

        assertThat(execType(dataSource)).isEqualTo(EXECUTED);
    }

    /**
     * Verifies the shared changeset is marked as ran, not failed, when the table already exists.
     *
     * @throws Exception when Liquibase fails
     */
    @Test
    void existingTableIsMarkedRan() throws Exception {
        runChangelog(PREMADE_MODULE, premadeDataSource);

        assertThat(execType(premadeDataSource)).isEqualTo(MARK_RAN);
    }

    /**
     * Verifies the first call runs the work and stores its result, and a repeat in a later transaction returns that
     * result without running the work again.
     */
    @Test
    void repeatReturnsFirstResultWithoutRunningWork() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();

        Issued first = callAs(tenant, key, request(QUANTITY), OPERATION);
        Issued repeat = callAs(tenant, key, request(QUANTITY), OPERATION);

        assertThat(repeat).isEqualTo(first);
        assertThat(runs).hasValue(ONCE);
        assertThat(jsonMapper.readValue(storedResponse(tenant, OPERATION, key), Issued.class)).isEqualTo(first);
    }

    /**
     * Verifies a key reused with a different request is rejected with {@code COMMON_IDEMPOTENCY_KEY_REUSED}, and the
     * work does not run again.
     */
    @Test
    void reusedKeyWithDifferentRequestIsRejected() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        callAs(tenant, key, request(QUANTITY), OPERATION);
        IssueStock different = request(OTHER_QUANTITY);

        assertThatThrownBy(() -> callAs(tenant, key, different, OPERATION))
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.IDEMPOTENCY_KEY_REUSED));
        assertThat(runs).hasValue(ONCE);
    }

    /**
     * Verifies one key is separate per tenant and per operation: each runs its own work.
     */
    @Test
    void keysAreSeparatePerTenantAndOperation() {
        IdempotencyKey key = newKey();
        TenantId tenant = newTenant();

        callAs(tenant, key, request(QUANTITY), OPERATION);
        callAs(newTenant(), key, request(QUANTITY), OPERATION);
        callAs(tenant, key, request(QUANTITY), OTHER_OPERATION);

        assertThat(runs).hasValue(THRICE);
    }

    /**
     * Verifies work that throws leaves no record, so a retry with the same key runs the work again.
     */
    @Test
    void failedWorkLeavesNothingBehind() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        IssueStock command = request(QUANTITY);

        assertThatThrownBy(() -> TenantContext.callAs(tenant, () -> inTransaction(() ->
                commandIdempotency.call(OPERATION, key, command, Issued.class, this::failingWork))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(WORK_FAILED);
        callAs(tenant, key, command, OPERATION);

        assertThat(runs).hasValue(TWICE);
    }

    /**
     * Verifies a first call whose transaction rolls back leaves no record, so a retry runs the work again.
     */
    @Test
    void rolledBackCallLeavesNothingBehind() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        IssueStock command = request(QUANTITY);

        TenantContext.runAs(tenant, () -> transaction.executeWithoutResult(status -> {
            commandIdempotency.call(OPERATION, key, command, Issued.class, this::countedWork);
            status.setRollbackOnly();
        }));
        callAs(tenant, key, command, OPERATION);

        assertThat(runs).hasValue(TWICE);
    }

    /**
     * Verifies {@code run} stores JSON {@code null}, skips the work on a repeat, and rejects a reused key with a
     * different request.
     */
    @Test
    void runIsIdempotent() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        IssueStock different = request(OTHER_QUANTITY);

        runAs(tenant, key, request(QUANTITY));
        runAs(tenant, key, request(QUANTITY));

        assertThat(runs).hasValue(ONCE);
        assertThat(storedResponse(tenant, OPERATION, key)).isEqualTo(JSON_NULL);
        assertThatThrownBy(() -> runAs(tenant, key, different))
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.IDEMPOTENCY_KEY_REUSED));
    }

    /**
     * Verifies a record without a response, which only a manual edit can leave, fails clearly instead of returning
     * nothing.
     */
    @Test
    void recordWithoutResponseFails() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        IssueStock command = request(QUANTITY);
        jdbc.update(CLAIM_WITHOUT_RESPONSE_SQL, UuidBytes.toBytes(tenant.value()), OPERATION, key.value(),
                requestHasher.hash(command), LocalDateTime.now(ZoneOffset.UTC));

        assertThatThrownBy(() -> callAs(tenant, key, command, OPERATION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_IDEMPOTENCY_RESPONSE_MISSING, OPERATION, key));
        assertThat(runs).hasValue(NEVER);
    }

    /**
     * Verifies a call outside any transaction is refused instead of autocommitting its record on its own.
     */
    @Test
    void callOutsideTransactionIsRefused() {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        IssueStock command = request(QUANTITY);

        assertThatThrownBy(() -> TenantContext.callAs(tenant, () ->
                commandIdempotency.call(OPERATION, key, command, Issued.class, this::countedWork)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }

    /**
     * Verifies two concurrent calls with one key run the work exactly once: the second waits on MySQL's row lock until
     * the first commits, then returns the first call's result.
     *
     * @throws Exception when a call fails or times out
     */
    @Test
    void concurrentDuplicatesRunWorkOnce() throws Exception {
        TenantId tenant = newTenant();
        IdempotencyKey key = newKey();
        CountDownLatch firstClaimed = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        ExecutorService threads = Executors.newFixedThreadPool(THREADS);
        try {
            Future<Issued> first = threads.submit(() -> TenantContext.callAs(tenant, () -> inTransaction(() ->
                    commandIdempotency.call(OPERATION, key, request(QUANTITY), Issued.class, () -> {
                        firstClaimed.countDown();
                        awaitQuietly(releaseFirst);
                        return countedWork();
                    }))));
            assertThat(firstClaimed.await(RESULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            Future<Issued> second = threads.submit(() -> callAs(tenant, key, request(QUANTITY), OPERATION));
            await().atMost(LOCK_WAIT_TIMEOUT).until(() -> lockWaits() > 0);
            releaseFirst.countDown();

            Issued firstResult = first.get(RESULT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertThat(second.get(RESULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(firstResult);
            assertThat(runs).hasValue(ONCE);
        } finally {
            releaseFirst.countDown();
            threads.shutdownNow();
        }
    }

    /**
     * Calls the command as {@code tenant} in a new module transaction, with work that counts its runs.
     *
     * @param tenant    the tenant
     * @param key       the idempotency key
     * @param command   the request
     * @param operation the operation
     * @return the result
     */
    private Issued callAs(TenantId tenant, IdempotencyKey key, IssueStock command, String operation) {
        return TenantContext.callAs(tenant, () -> inTransaction(() ->
                commandIdempotency.call(operation, key, command, Issued.class, this::countedWork)));
    }

    /**
     * Runs the void command as {@code tenant} in a new module transaction, with work that counts its runs.
     *
     * @param tenant  the tenant
     * @param key     the idempotency key
     * @param command the request
     */
    private void runAs(TenantId tenant, IdempotencyKey key, IssueStock command) {
        TenantContext.runAs(tenant, () -> transaction.executeWithoutResult(status ->
                commandIdempotency.run(OPERATION, key, command, runs::incrementAndGet)));
    }

    /**
     * Counts a run and returns a fresh result, so a replayed result is distinguishable from a re-run.
     *
     * @return the result
     */
    private Issued countedWork() {
        runs.incrementAndGet();
        return new Issued(Ids.newId(), QUANTITY);
    }

    /**
     * Counts a run and fails, as a command whose business rule refuses it would.
     *
     * @return never
     * @throws IllegalStateException always
     */
    private Issued failingWork() {
        runs.incrementAndGet();
        throw new IllegalStateException(WORK_FAILED);
    }

    /**
     * Runs {@code work} in a new module transaction.
     *
     * @param work the work
     * @param <T>  the result type
     * @return what {@code work} returned
     */
    private static <T> T inTransaction(Supplier<T> work) {
        return transaction.execute(status -> work.get());
    }

    /**
     * Returns a new tenant, so no other test's records belong to it.
     *
     * @return the tenant
     */
    private static TenantId newTenant() {
        return TenantId.of(Ids.newId());
    }

    /**
     * Returns a new idempotency key.
     *
     * @return the key
     */
    private static IdempotencyKey newKey() {
        return IdempotencyKey.of(Ids.newId());
    }

    /**
     * Returns a sample request for {@code quantity}.
     *
     * @param quantity the quantity
     * @return the request
     */
    private static IssueStock request(long quantity) {
        return new IssueStock(LOCATION, Map.of(PRODUCT, quantity));
    }

    /**
     * Reads a record's stored response straight from the table.
     *
     * @param tenant    the tenant
     * @param operation the operation
     * @param key       the idempotency key
     * @return the response JSON
     */
    private static String storedResponse(TenantId tenant, String operation, IdempotencyKey key) {
        return jdbc.queryForObject(RESPONSE_SQL, String.class, UuidBytes.toBytes(tenant.value()), operation,
                key.value());
    }

    /**
     * Returns how the shared changeset was applied on {@code moduleDataSource}.
     *
     * @param moduleDataSource the module's pool
     * @return its {@code EXECTYPE}
     */
    private static String execType(HikariDataSource moduleDataSource) {
        List<String> types = new JdbcTemplate(moduleDataSource).queryForList(EXEC_TYPE_SQL, String.class, CHANGESET);
        assertThat(types).hasSize(ONCE);
        return types.getFirst();
    }

    /**
     * Returns how many transactions on the server are waiting for a lock, read as root.
     *
     * @return the number of waiting transactions
     * @throws SQLException when the query fails
     */
    private static int lockWaits() throws SQLException {
        try (Connection root = DriverManager.getConnection(MYSQL.getJdbcUrl(), ROOT_USER, MYSQL.getPassword());
             Statement statement = root.createStatement();
             var rows = statement.executeQuery(LOCK_WAITS_SQL)) {
            rows.next();
            return rows.getInt(FIRST_COLUMN);
        }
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
     * Runs {@code sql} as root on the container.
     *
     * @param sql the statement
     * @throws SQLException when it fails
     */
    private static void runAsRoot(String sql) throws SQLException {
        try (Connection root = DriverManager.getConnection(MYSQL.getJdbcUrl(), ROOT_USER, MYSQL.getPassword());
             Statement statement = root.createStatement()) {
            statement.execute(sql);
        }
    }

    /**
     * Waits for {@code latch}, keeping the thread's interrupt flag if interrupted.
     *
     * @param latch the latch
     */
    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(RESULT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * A sample command, with a map so the request hash depends on its content.
     *
     * @param location the location
     * @param lines    quantity per product
     */
    record IssueStock(String location, Map<String, Long> lines) {
    }

    /**
     * A sample result; each run gets a new {@code movementId}, so a replay is distinguishable from a re-run.
     *
     * @param movementId the posted movement
     * @param quantity   the quantity issued
     */
    record Issued(UUID movementId, long quantity) {
    }
}
