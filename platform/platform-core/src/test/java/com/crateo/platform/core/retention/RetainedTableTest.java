package com.crateo.platform.core.retention;

import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.retention.RetentionConstants.COLUMN_PROCESSED_AT;
import static com.crateo.platform.core.retention.RetentionConstants.DELETE_EXPIRED_SQL_FORMAT;
import static com.crateo.platform.core.retention.RetentionConstants.TABLE_IDEMPOTENCY_RECORD;
import static com.crateo.platform.core.retention.RetentionConstants.TABLE_OUTBOX_EVENT;
import static com.crateo.platform.core.retention.RetentionConstants.TABLE_PROCESSED_EVENT;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Tests {@code RetainedTable}: each table's name, and that its delete runs on the table's own time column.
 */
class RetainedTableTest {

    /**
     * Verifies each table's name and delete statement.
     */
    @Test
    void eachTableDeletesOnItsTimeColumn() {
        assertTable(RetainedTable.OUTBOX_EVENT, TABLE_OUTBOX_EVENT, COLUMN_CREATED_AT);
        assertTable(RetainedTable.PROCESSED_EVENT, TABLE_PROCESSED_EVENT, COLUMN_PROCESSED_AT);
        assertTable(RetainedTable.IDEMPOTENCY_RECORD, TABLE_IDEMPOTENCY_RECORD, COLUMN_CREATED_AT);
    }

    /**
     * Asserts {@code table}'s name and delete statement.
     *
     * @param table      the entry
     * @param name       the expected table name
     * @param timeColumn the expected time column
     */
    private static void assertTable(RetainedTable table, String name, String timeColumn) {
        assertThat(table.tableName()).isEqualTo(name);
        assertThat(table.deleteExpiredSql())
                .isEqualTo(String.format(DELETE_EXPIRED_SQL_FORMAT, name, timeColumn, timeColumn));
    }
}
