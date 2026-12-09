package com.crateo.platform.core.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code AbstractRetainedRecords}: it returns the module, pool and table it was given.
 */
class AbstractRetainedRecordsTest {

    private static final String MODULE = "alpha";

    private final DataSource dataSource = mock(DataSource.class);

    /**
     * Verifies the accessors return what the subclass passed.
     */
    @Test
    void returnsModulePoolAndTable() {
        Records records = new Records(MODULE, dataSource, RetainedTable.PROCESSED_EVENT);

        assertThat(records.module()).isEqualTo(MODULE);
        assertThat(records.dataSource()).isSameAs(dataSource);
        assertThat(records.retainedTable()).isEqualTo(RetainedTable.PROCESSED_EVENT);
    }

    /**
     * A minimal subclass.
     */
    static class Records extends AbstractRetainedRecords {

        /**
         * Passes everything to the base class.
         *
         * @param module        the module
         * @param dataSource    the pool
         * @param retainedTable the table
         */
        Records(String module, DataSource dataSource, RetainedTable retainedTable) {
            super(module, dataSource, retainedTable);
        }
    }
}
