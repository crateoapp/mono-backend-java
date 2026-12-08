package com.crateo.platform.core;

import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Constants for {@code platform-core}. Shared contract constants (error codes, page sizes, field names) live in
 * {@code com.crateo.platform.contracts.Constants}; this class holds only what the Spring-side platform needs.
 */
public final class CoreConstants {

    /* ---------- Database settings (crateo.db.*) ---------- */
    public static final String DB_PROPERTIES_PREFIX = "crateo.db";
    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65_535;
    /** Design doc §5: pools stay small (3–10) so nine pools fit the cluster's connection limit. */
    public static final int MIN_POOL_SIZE = 1;
    public static final int MAX_POOL_SIZE = 10;
    public static final int MIN_IDLE_CONNECTIONS = 0;
    /** {@code @DefaultValue} takes text, so the defaults are kept as strings. */
    public static final String DEFAULT_MAX_POOL_SIZE = "5";
    public static final String DEFAULT_MIN_IDLE = "1";
    public static final String DEFAULT_CONNECTION_TIMEOUT = "5s";
    public static final String DEFAULT_IDLE_TIMEOUT = "10m";
    public static final String DEFAULT_MAX_LIFETIME = "30m";
    public static final String DEFAULT_LEAK_DETECTION_THRESHOLD = "0s";
    public static final String MASKED_SECRET = "****";
    public static final String MODULE_DB_TO_STRING_FORMAT =
            "ModuleDatabaseProperties[schema=%s, username=%s, password=%s, maxPoolSize=%d, minIdle=%d]";

    /* ---------- Per-module persistence ---------- */
    public static final String JDBC_URL_FORMAT = "jdbc:mysql://%s:%d/%s";
    public static final String JDBC_URL_WITH_PARAMETERS_FORMAT = "%s?%s";
    public static final String POOL_NAME_FORMAT = "crateo-%s";
    /** Design doc §5: READ COMMITTED avoids MySQL's default gap locks, which deadlock under concurrent inserts. */
    public static final String TRANSACTION_ISOLATION = "TRANSACTION_READ_COMMITTED";
    public static final String CHANGELOG_PATH_FORMAT = "classpath:db/changelog/%s/db.changelog-master.yaml";
    public static final String HIBERNATE_SCHEMA_ACTION_NONE = "none";
    public static final String UTC = "UTC";
    public static final int JDBC_BATCH_SIZE = 50;

    /* ---------- Problem details (RFC 9457 error responses) ---------- */
    public static final String PROBLEM_CODE = "code";
    public static final String PROBLEM_TRACE_ID = "traceId";
    public static final String PROBLEM_ERRORS = "errors";
    /** MDC key Spring Boot's tracing uses for the current trace ID. */
    public static final String MDC_TRACE_ID = "traceId";
    /** Client-visible details. Fixed text, so parser or framework internals are never echoed to clients. */
    public static final String DETAIL_INVALID_REQUEST = "The request has invalid values; see errors";
    public static final String DETAIL_UNREADABLE_BODY = "The request body is missing or is not valid JSON";
    public static final String DETAIL_INTERNAL_ERROR = "An unexpected error occurred";
    /** Used when a constraint has no message, so a field error always says something. */
    public static final String MSG_INVALID_VALUE = "is invalid";
    /** Field name reported when an error names no field or parameter. */
    public static final String FIELD_UNNAMED = "request";

    /* ---------- Tenancy ---------- */
    /**
     * The tenant identifier Hibernate sees inside a system scope. It is the root tenant, so no tenant filter applies.
     * Never a real business ID (UUIDv7 IDs are never all zeros).
     */
    public static final UUID SYSTEM_TENANT_ID = new UUID(0L, 0L);
    public static final String MSG_NO_TENANT =
            "No tenant is set: run this code inside TenantContext.runAs or TenantContext.runAsSystem";
    public static final String MSG_SYSTEM_SCOPE_HAS_NO_TENANT =
            "Running as system, which has no tenant: run tenant work inside TenantContext.runAs";
    public static final String MSG_TENANT_SWITCH = "Already running as %s; cannot switch to %s";
    public static final String SCOPE_SYSTEM = "system";
    public static final String SCOPE_TENANT_FORMAT = "tenant %s";
    public static final String FIELD_TENANT = "tenant";
    public static final String FIELD_WORK = "work";

    /* ---------- Outbox and processed events ---------- */
    /** Length of a UUID stored as {@code BINARY(16)}. */
    public static final int UUID_BYTES = 16;
    /** Column sizes of {@code outbox_event} and {@code processed_event} (see the platform changelogs). */
    public static final int MAX_AGGREGATE_TYPE_LENGTH = 64;
    public static final int MAX_AGGREGATE_ID_LENGTH = 64;
    public static final int MAX_EVENT_TYPE_LENGTH = 128;
    public static final int MAX_TOPIC_LENGTH = 255;
    public static final int MAX_CONSUMER_LENGTH = 128;
    public static final String INSERT_OUTBOX_EVENT_SQL = "INSERT INTO outbox_event (event_id, business_id, "
            + "aggregate_type, aggregate_id, event_type, topic, payload, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    public static final String INSERT_PROCESSED_EVENT_SQL =
            "INSERT INTO processed_event (event_id, consumer, processed_at) VALUES (?, ?, ?)";
    public static final String MSG_NO_MODULE_TRANSACTION =
            "No %s transaction is active: write events, processed markers and idempotency records inside the module's "
                    + "transaction";
    public static final String FIELD_ID = "id";
    public static final String FIELD_EVENT = "event";
    public static final String FIELD_TOPIC = "topic";
    public static final String FIELD_CONSUMER = "consumer";
    public static final String FIELD_DATA_SOURCE = "dataSource";
    public static final String FIELD_JDBC = "jdbc";
    public static final String FIELD_REPOSITORY = "repository";
    public static final String FIELD_JSON_MAPPER = "jsonMapper";
    public static final String FIELD_CLOCK = "clock";
    public static final String FIELD_CURRENT_ACTOR = "currentActor";

    /* ---------- Command idempotency ---------- */
    /** Column size of {@code idempotency_record.operation} (see the platform changelog). */
    public static final int MAX_OPERATION_LENGTH = 64;
    public static final String SHA_256 = "SHA-256";
    public static final String INSERT_IDEMPOTENCY_RECORD_SQL = "INSERT INTO idempotency_record (business_id, "
            + "operation, idempotency_key, request_hash, created_at) VALUES (?, ?, ?, ?, ?)";
    public static final String UPDATE_IDEMPOTENCY_RESPONSE_SQL = "UPDATE idempotency_record SET response = ? "
            + "WHERE business_id = ? AND operation = ? AND idempotency_key = ?";
    public static final String SELECT_IDEMPOTENCY_RECORD_SQL = "SELECT request_hash, response "
            + "FROM idempotency_record WHERE business_id = ? AND operation = ? AND idempotency_key = ?";
    public static final String COLUMN_REQUEST_HASH = "request_hash";
    public static final String COLUMN_RESPONSE = "response";
    public static final String MSG_IDEMPOTENCY_KEY_REUSED =
            "Idempotency key %s was already used for %s with a different request";
    public static final String MSG_IDEMPOTENCY_RESPONSE_MISSING = "Idempotency record for %s %s has no response";
    public static final String MSG_NO_DIGEST = "Message digest %s is not available";
    /** {@code StoredRecord.toString} format: the hash as hex, then the response. */
    public static final String STORED_RECORD_FORMAT = "StoredRecord[requestHash=%s, response=%s]";
    public static final String FIELD_OPERATION = "operation";
    public static final String FIELD_REQUEST = "request";
    public static final String FIELD_RESULT_TYPE = "resultType";
    public static final String FIELD_REQUEST_HASHER = "requestHasher";
    public static final String FIELD_ALGORITHM = "algorithm";

    /* ---------- Retention (crateo.retention.*) ---------- */
    public static final String RETENTION_PROPERTIES_PREFIX = "crateo.retention";
    public static final String RETENTION_ENABLED = "enabled";
    public static final String TRUE = "true";
    /** {@code @DefaultValue} takes text, so the defaults are kept as strings. */
    public static final String DEFAULT_RETENTION_CRON = "0 0 3 * * *";
    public static final String DEFAULT_RETENTION_ZONE = "Africa/Lagos";
    public static final String DEFAULT_OUTBOX_EVENT_RETENTION = "7d";
    /** A day longer than Kafka's 7-day topic retention, which deletes whole segments and can keep events longer. */
    public static final String DEFAULT_PROCESSED_EVENT_RETENTION = "8d";
    public static final String DEFAULT_IDEMPOTENCY_RECORD_RETENTION = "7d";
    public static final String DEFAULT_RETENTION_BATCH_SIZE = "1000";
    public static final String DEFAULT_RETENTION_MAX_BATCHES = "1000";
    /** Shortest retention allowed, so a typo can never delete records still in use. */
    public static final long MIN_RETENTION_DAYS = 1L;
    public static final int MIN_RETENTION_BATCH_SIZE = 1;
    /** Largest batch, so one delete never holds its locks for long. */
    public static final int MAX_RETENTION_BATCH_SIZE = 10_000;
    public static final int MIN_RETENTION_MAX_BATCHES = 1;
    public static final String TABLE_OUTBOX_EVENT = "outbox_event";
    public static final String TABLE_PROCESSED_EVENT = "processed_event";
    public static final String TABLE_IDEMPOTENCY_RECORD = "idempotency_record";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_PROCESSED_AT = "processed_at";
    /** Oldest rows first, along the time column's index; table and column come from {@code RetainedTable} only. */
    public static final String DELETE_EXPIRED_SQL_FORMAT = "DELETE FROM %s WHERE %s < ? ORDER BY %s LIMIT ?";
    public static final String RETENTION_JOB_NAME = "RETENTION";
    /** Longer than the slowest run (every module, every table, up to the cap), so the lock never expires mid-run. */
    public static final String DEFAULT_RETENTION_LOCK_TTL = "1h";
    /** Four attempts with delays of 1s, 2s and 4s: about 7 seconds of Redis trouble before the run is skipped. */
    public static final String DEFAULT_RETENTION_LOCK_ATTEMPTS = "4";
    public static final String DEFAULT_RETENTION_LOCK_RETRY_DELAY = "1s";
    public static final String DEFAULT_RETENTION_LOCK_RETRY_MULTIPLIER = "2.0";
    public static final int MIN_RETAINED_TABLES = 1;
    public static final String FIELD_TABLES = "tables";
    public static final String FIELD_RETAINED_TABLE = "retainedTable";
    public static final String FIELD_PROPERTIES = "properties";
    public static final String FIELD_CLEANERS = "cleaners";

    /* ---------- Cron jobs ---------- */
    public static final String FIELD_JOBS = "jobs";
    public static final String FIELD_JOB_LOCK = "jobLock";
    public static final String FIELD_REDIS = "redis";
    public static final String FIELD_LOCK_KEY = "lockKey";
    public static final String FIELD_LOCK_TOKEN = "lockToken";
    public static final String FIELD_LOCK_TTL = "lockTtl";
    /** Upper-case SNAKE_CASE, e.g. {@code RETENTION} or {@code INVOICE_SAGA_RECOVERY}. */
    public static final Pattern JOB_NAME_PATTERN = Pattern.compile("^[A-Z][A-Z0-9]*+(?:_[A-Z0-9]++)*+$");
    /** One Redis key per job, shared by every instance: {@code crateo:platform:job:<name>}. */
    public static final String JOB_LOCK_KEY_FORMAT = "crateo:platform:job:%s";
    /** Deletes the lock only when it still holds this run's token, so a run never frees another instance's lock. */
    public static final String RELEASE_JOB_LOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
    /** What the release script returns when it deleted the lock. */
    public static final long JOB_LOCK_RELEASED = 1L;
    public static final long MIN_JOB_LOCK_TTL_SECONDS = 1L;
    public static final Duration MIN_JOB_LOCK_TTL = Duration.ofSeconds(MIN_JOB_LOCK_TTL_SECONDS);
    public static final int MIN_JOB_LOCK_ATTEMPTS = 1;
    /** With {@code MAX_JOB_LOCK_RETRY_DELAY}, bounds a run's wait for Redis to four waits of 30s: two minutes. */
    public static final int MAX_JOB_LOCK_ATTEMPTS = 5;
    /** A retry delay of zero retries at once; only a negative one is invalid. */
    public static final long MIN_JOB_LOCK_RETRY_DELAY_NANOS = 0L;
    public static final long MAX_JOB_LOCK_RETRY_DELAY_SECONDS = 30L;
    /** The longest wait before any retry; a growing delay stops here. */
    public static final Duration MAX_JOB_LOCK_RETRY_DELAY = Duration.ofSeconds(MAX_JOB_LOCK_RETRY_DELAY_SECONDS);
    /** Attempts are counted from 1 in logs, so "attempt 1 of 4" is the first try. */
    public static final int FIRST_LOCK_ATTEMPT = 1;
    public static final double MIN_JOB_LOCK_RETRY_MULTIPLIER = 1.0;
    /** The same minimum as text, for {@code @DecimalMin}. */
    public static final String MIN_JOB_LOCK_RETRY_MULTIPLIER_TEXT = "1.0";
    public static final String MSG_INVALID_CRON = "is not a valid cron expression";
    public static final String MSG_JOB_INVALID_CRON = "Job %s has an invalid cron expression '%s'";
    public static final String MSG_JOB_INVALID_NAME =
            "Job name '%s' must be upper-case SNAKE_CASE, e.g. RETENTION or INVOICE_SAGA_RECOVERY";
    public static final String MSG_JOB_DUPLICATE_NAME = "More than one job is named %s; job names must be unique";
    public static final String MSG_JOB_BLANK_LOCK_KEY = "Job %s has a blank lock key";
    public static final String MSG_JOB_INVALID_LOCK_TTL = "Job %s has a lock TTL of %s; it must be at least %d second";
    public static final String MSG_JOB_INVALID_LOCK_ATTEMPTS =
            "Job %s has %d lock attempts; it must have between %d and %d";
    public static final String MSG_JOB_INVALID_LOCK_RETRY_DELAY =
            "Job %s has a lock retry delay of %s; it must be between zero and %s";
    public static final String MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER =
            "Job %s has a lock retry multiplier of %s; it must be at least %s";

    /* ---------- Messages (String.format) ---------- */
    public static final String MSG_MISSING_MODULE_DB = "No database settings for module %s: add %s.modules.%s";
    public static final String FIELD_MODULE = "module";
    public static final String FIELD_PACKAGE_TO_SCAN = "packageToScan";

    /**
     * Not instantiable.
     */
    private CoreConstants() {
    }
}
