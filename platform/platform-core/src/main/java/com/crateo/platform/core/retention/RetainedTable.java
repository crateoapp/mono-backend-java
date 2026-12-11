package com.crateo.platform.core.retention;

import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.retention.RetentionConstants.COLUMN_PROCESSED_AT;
import static com.crateo.platform.core.retention.RetentionConstants.DELETE_EXPIRED_SQL_FORMAT;
import static com.crateo.platform.core.retention.RetentionConstants.TABLE_IDEMPOTENCY_RECORD;
import static com.crateo.platform.core.retention.RetentionConstants.TABLE_OUTBOX_EVENT;
import static com.crateo.platform.core.retention.RetentionConstants.TABLE_PROCESSED_EVENT;

/**
 * The platform tables whose rows are only needed for a while, then deleted by the nightly retention job. Each has an
 * index on its time column, so the delete walks the index instead of scanning the table.
 */
public enum RetainedTable {

    /** Published events, kept for debugging (design doc §6). */
    OUTBOX_EVENT(TABLE_OUTBOX_EVENT, COLUMN_CREATED_AT),

    /** Markers of handled events, kept while Kafka could still redeliver the event. */
    PROCESSED_EVENT(TABLE_PROCESSED_EVENT, COLUMN_PROCESSED_AT),

    /** First results of commands, kept while a client could still retry the command. */
    IDEMPOTENCY_RECORD(TABLE_IDEMPOTENCY_RECORD, COLUMN_CREATED_AT);

    private final String tableName;
    private final String deleteExpiredSql;

    /**
     * Creates the entry.
     *
     * @param tableName  the table
     * @param timeColumn the indexed column holding when the row was written
     */
    RetainedTable(String tableName, String timeColumn) {
        this.tableName = tableName;
        this.deleteExpiredSql = String.format(DELETE_EXPIRED_SQL_FORMAT, tableName, timeColumn, timeColumn);
    }

    /**
     * Returns the table's name.
     *
     * @return the name, e.g. {@code outbox_event}
     */
    public String tableName() {
        return tableName;
    }

    /**
     * Returns the statement that deletes one batch of expired rows, oldest first. Its parameters are the cutoff time
     * (a UTC wall-clock time) and the batch size.
     *
     * @return the statement
     */
    String deleteExpiredSql() {
        return deleteExpiredSql;
    }
}
