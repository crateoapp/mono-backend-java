package com.crateo.platform.core.retention;

/**
 * Constants for retention cleanup: the {@code crateo.retention} settings, their defaults and limits, the retained
 * tables and columns, and the delete statement.
 */
public final class RetentionConstants {

    /* ---------- Settings (crateo.retention.*) ---------- */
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
    /** Longer than the slowest run (every module, every table, up to the cap), so the lock never expires mid-run. */
    public static final String DEFAULT_RETENTION_LOCK_TTL = "1h";
    /** Four attempts with delays of 1s, 2s and 4s: about 7 seconds of Redis trouble before the run is skipped. */
    public static final String DEFAULT_RETENTION_LOCK_ATTEMPTS = "4";
    public static final String DEFAULT_RETENTION_LOCK_RETRY_DELAY = "1s";
    public static final String DEFAULT_RETENTION_LOCK_RETRY_MULTIPLIER = "2.0";
    /** Shortest retention allowed, so a typo can never delete records still in use. */
    public static final long MIN_RETENTION_DAYS = 1L;
    public static final int MIN_RETENTION_BATCH_SIZE = 1;
    /** Largest batch, so one delete never holds its locks for long. */
    public static final int MAX_RETENTION_BATCH_SIZE = 10_000;
    public static final int MIN_RETENTION_MAX_BATCHES = 1;
    public static final int MIN_RETAINED_TABLES = 1;

    /* ---------- Cleanup ---------- */
    public static final String RETENTION_JOB_NAME = "RETENTION";
    public static final String TABLE_OUTBOX_EVENT = "outbox_event";
    public static final String TABLE_PROCESSED_EVENT = "processed_event";
    public static final String TABLE_IDEMPOTENCY_RECORD = "idempotency_record";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_PROCESSED_AT = "processed_at";
    /** Oldest rows first, along the time column's index; table and column come from {@code RetainedTable} only. */
    public static final String DELETE_EXPIRED_SQL_FORMAT = "DELETE FROM %s WHERE %s < ? ORDER BY %s LIMIT ?";
    public static final int NO_EXPIRED_ROWS = 0;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_TABLES = "tables";
    public static final String FIELD_RETAINED_TABLE = "retainedTable";
    public static final String FIELD_PROPERTIES = "properties";
    public static final String FIELD_CLEANERS = "cleaners";

    /**
     * Not instantiable.
     */
    private RetentionConstants() {
    }
}
