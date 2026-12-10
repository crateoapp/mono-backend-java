package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceTestFixtures.createModuleSchema;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.defaultPool;
import static com.crateo.platform.core.persistence.PersistenceTestFixtures.moduleSettings;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_CRON;
import static com.crateo.platform.core.retention.RetentionConstants.DEFAULT_RETENTION_ZONE;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.platform.test.containers.ContainerConstants.MYSQL_PORT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.core.retention.RetainedTable;
import com.crateo.platform.core.retention.RetentionCleaner;
import com.crateo.platform.core.retention.RetentionProperties;
import com.crateo.platform.test.containers.TestContainers;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Proves {@code RetentionCleaner} on a real MySQL, on tables built by the platform changelogs: each table loses only
 * rows older than its own retention (a row exactly at the cutoff is kept), batches repeat until one comes back short,
 * the per-run cap leaves the newest expired rows for the next run, and tables the module doesn't have are untouched.
 */
@Tag(INTEGRATION)
@Testcontainers
class RetentionIntegrationTest {

    private static final String URL_PARAMETERS = "connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
    private static final String MODULE = "retention";
    private static final String SCHEMA = "crateo_retention";
    private static final String USER = "crateo_retention";
    private static final String PASSWORD = "retention-secret";
    private static final Instant NOW = Instant.parse("2026-12-08T02:00:00Z");
    private static final Duration OUTBOX_RETENTION = Duration.ofDays(7);
    private static final Duration PROCESSED_RETENTION = Duration.ofDays(8);
    private static final Duration IDEMPOTENCY_RETENTION = Duration.ofDays(7);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration BETWEEN_RETENTIONS = Duration.ofDays(7).plusHours(12);
    private static final int BATCH_SIZE = 1000;
    private static final int MAX_BATCHES = 1000;
    private static final int SMALL_BATCH = 2;
    private static final int TWO_BATCHES = 2;
    private static final int FIVE_ROWS = 5;
    private static final int FOUR_ROWS = 4;
    private static final int ONE_ROW = 1;
    private static final int NO_ROWS = 0;
    /** Of the three rows around a cutoff, the one at it and the one after it stay. */
    private static final int KEPT_AROUND_CUTOFF = 2;
    private static final Instant NEWEST_EXPIRED = NOW.minus(PROCESSED_RETENTION).minus(A_SECOND);
    private static final int LOCK_ATTEMPTS = 4;
    private static final double LOCK_RETRY_MULTIPLIER = 2.0;
    private static final RetentionProperties.Lock LOCK = new RetentionProperties.Lock(Duration.ofHours(1),
            LOCK_ATTEMPTS, Duration.ofSeconds(1), LOCK_RETRY_MULTIPLIER);
    private static final List<String> TRUNCATE_SQL = List.of("TRUNCATE TABLE outbox_event",
            "TRUNCATE TABLE processed_event", "TRUNCATE TABLE idempotency_record");
    private static final String INSERT_OUTBOX_SQL = "INSERT INTO outbox_event (event_id, business_id, aggregate_type,"
            + " aggregate_id, event_type, topic, payload, created_at) VALUES (UUID_TO_BIN(UUID()), UUID_TO_BIN(UUID()),"
            + " 'Thing', 'thing-1', 'ThingHappened', 'crateo.retention.thing-happened.v1', '{}', ?)";
    private static final String INSERT_PROCESSED_SQL = "INSERT INTO processed_event (event_id, consumer, processed_at)"
            + " VALUES (UUID_TO_BIN(UUID()), 'retention.thing-happened', ?)";
    private static final String INSERT_IDEMPOTENCY_SQL = "INSERT INTO idempotency_record (business_id, operation,"
            + " idempotency_key, request_hash, response, created_at) VALUES (UUID_TO_BIN(UUID()), 'thing.create',"
            + " UUID(), UNHEX(SHA2('request', 256)), NULL, ?)";
    private static final String COUNT_OUTBOX_SQL = "SELECT COUNT(*) FROM outbox_event";
    private static final String COUNT_PROCESSED_SQL = "SELECT COUNT(*) FROM processed_event";
    private static final String COUNT_IDEMPOTENCY_SQL = "SELECT COUNT(*) FROM idempotency_record";
    private static final String OLDEST_OUTBOX_SQL = "SELECT MIN(created_at) FROM outbox_event";

    @Container
    private static final MySQLContainer MYSQL = TestContainers.mysql();

    private static HikariDataSource dataSource;
    private static JdbcTemplate jdbc;

    /**
     * As root, creates the module's schema and user; then builds its pool and runs its changelog, which creates all
     * three retained tables.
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
        jdbc = new JdbcTemplate(dataSource);
    }

    /**
     * Closes the pool.
     */
    @AfterAll
    static void tearDown() {
        dataSource.close();
    }

    /**
     * Empties the three tables, so each test counts only its own rows.
     */
    @BeforeEach
    void emptyTables() {
        TRUNCATE_SQL.forEach(jdbc::execute);
    }

    /**
     * Verifies each table loses only rows older than its own retention: a row a second past the cutoff goes, a row
     * exactly at it or newer stays, and a row between 7 and 8 days old goes from {@code outbox_event} but stays in
     * {@code processed_event}.
     */
    @Test
    void deletesOnlyRowsOlderThanEachTablesRetention() {
        insertAroundCutoff(INSERT_OUTBOX_SQL, OUTBOX_RETENTION);
        insertAroundCutoff(INSERT_PROCESSED_SQL, PROCESSED_RETENTION);
        insertAroundCutoff(INSERT_IDEMPOTENCY_SQL, IDEMPOTENCY_RETENTION);
        insertAged(INSERT_OUTBOX_SQL, BETWEEN_RETENTIONS);
        insertAged(INSERT_PROCESSED_SQL, BETWEEN_RETENTIONS);

        cleaner(EnumSet.allOf(RetainedTable.class), BATCH_SIZE, MAX_BATCHES).purge();

        assertThat(count(COUNT_OUTBOX_SQL)).isEqualTo(KEPT_AROUND_CUTOFF);
        assertThat(count(COUNT_PROCESSED_SQL)).isEqualTo(KEPT_AROUND_CUTOFF + ONE_ROW);
        assertThat(count(COUNT_IDEMPOTENCY_SQL)).isEqualTo(KEPT_AROUND_CUTOFF);
    }

    /**
     * Verifies batches repeat until one comes back short: five rows in batches of two (2, 2, 1), and four rows,
     * which end on an empty batch (2, 2, 0).
     */
    @Test
    void deletesEveryExpiredRowInBatches() {
        insertExpired(INSERT_OUTBOX_SQL, FIVE_ROWS);
        insertExpired(INSERT_PROCESSED_SQL, FOUR_ROWS);

        cleaner(EnumSet.of(RetainedTable.OUTBOX_EVENT, RetainedTable.PROCESSED_EVENT), SMALL_BATCH, MAX_BATCHES)
                .purge();

        assertThat(count(COUNT_OUTBOX_SQL)).isEqualTo(NO_ROWS);
        assertThat(count(COUNT_PROCESSED_SQL)).isEqualTo(NO_ROWS);
    }

    /**
     * Verifies the cap stops a run after its last batch, oldest rows first, leaving the newest expired row for the
     * next run.
     */
    @Test
    void stopsAtCapAndLeavesNewestForNextRun() {
        insertExpired(INSERT_OUTBOX_SQL, FIVE_ROWS);

        cleaner(EnumSet.of(RetainedTable.OUTBOX_EVENT), SMALL_BATCH, TWO_BATCHES).purge();

        assertThat(count(COUNT_OUTBOX_SQL)).isEqualTo(ONE_ROW);
        assertThat(jdbc.queryForObject(OLDEST_OUTBOX_SQL, LocalDateTime.class)).isEqualTo(utc(NEWEST_EXPIRED));
    }

    /**
     * Verifies a run with nothing expired deletes nothing, on a quiet night, logged at {@code DEBUG} only.
     */
    @Test
    void deletesNothingWhenNothingExpired() {
        insertAged(INSERT_OUTBOX_SQL, A_SECOND);
        insertAged(INSERT_PROCESSED_SQL, A_SECOND);
        insertAged(INSERT_IDEMPOTENCY_SQL, A_SECOND);

        cleaner(EnumSet.allOf(RetainedTable.class), BATCH_SIZE, MAX_BATCHES).purge();

        assertThat(count(COUNT_OUTBOX_SQL)).isEqualTo(ONE_ROW);
        assertThat(count(COUNT_PROCESSED_SQL)).isEqualTo(ONE_ROW);
        assertThat(count(COUNT_IDEMPOTENCY_SQL)).isEqualTo(ONE_ROW);
    }

    /**
     * Verifies a table the module doesn't list is left alone.
     */
    @Test
    void leavesUnlistedTablesAlone() {
        insertExpired(INSERT_OUTBOX_SQL, ONE_ROW);
        insertExpired(INSERT_PROCESSED_SQL, ONE_ROW);

        cleaner(EnumSet.of(RetainedTable.OUTBOX_EVENT), BATCH_SIZE, MAX_BATCHES).purge();

        assertThat(count(COUNT_OUTBOX_SQL)).isEqualTo(NO_ROWS);
        assertThat(count(COUNT_PROCESSED_SQL)).isEqualTo(ONE_ROW);
    }

    /**
     * Builds the module's cleaner at {@code NOW}.
     *
     * @param tables     the tables to clean
     * @param batchSize  rows per batch
     * @param maxBatches batches per table per run
     * @return the cleaner
     */
    private static RetentionCleaner cleaner(Set<RetainedTable> tables, int batchSize, int maxBatches) {
        RetentionProperties properties = new RetentionProperties(DEFAULT_RETENTION_CRON, DEFAULT_RETENTION_ZONE,
                OUTBOX_RETENTION, PROCESSED_RETENTION, IDEMPOTENCY_RETENTION, batchSize, maxBatches, LOCK);
        return new RetentionCleaner(MODULE, dataSource, tables, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /**
     * Inserts three rows around the cutoff of {@code retention}: a second older (expired), exactly at it, and a second
     * newer.
     *
     * @param insertSql the table's insert, taking the row's time
     * @param retention the table's retention
     */
    private static void insertAroundCutoff(String insertSql, Duration retention) {
        Instant cutoff = NOW.minus(retention);
        jdbc.update(insertSql, utc(cutoff.minus(A_SECOND)));
        jdbc.update(insertSql, utc(cutoff));
        jdbc.update(insertSql, utc(cutoff.plus(A_SECOND)));
    }

    /**
     * Inserts {@code rows} rows past every retention, each a second older than the last, so the first is the newest.
     *
     * @param insertSql the table's insert, taking the row's time
     * @param rows      how many
     */
    private static void insertExpired(String insertSql, int rows) {
        for (int row = 0; row < rows; row++) {
            jdbc.update(insertSql, utc(NEWEST_EXPIRED.minus(A_SECOND.multipliedBy(row))));
        }
    }

    /**
     * Inserts one row {@code age} old.
     *
     * @param insertSql the table's insert, taking the row's time
     * @param age       how old the row is
     */
    private static void insertAged(String insertSql, Duration age) {
        jdbc.update(insertSql, utc(NOW.minus(age)));
    }

    /**
     * Returns the result of a {@code COUNT(*)} query.
     *
     * @param sql the query
     * @return the count
     */
    private static int count(String sql) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class));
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
