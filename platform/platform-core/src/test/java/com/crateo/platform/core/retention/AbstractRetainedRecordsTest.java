package com.crateo.platform.core.retention;

import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code AbstractRetainedRecords}: it checks the module, pool and table, and returns them.
 */
class AbstractRetainedRecordsTest {

    private static final String MODULE = "alpha";
    private static final String BLANK = "   ";

    private final DataSource dataSource = mock(DataSource.class);

    /**
     * Verifies the constructor rejects a blank module and a {@code null} pool or table.
     */
    @Test
    void constructorRejectsInvalidArguments() {
        expectValidationFailure(() -> new Records(BLANK, dataSource, RetainedTable.OUTBOX_EVENT));
        expectValidationFailure(() -> new Records(MODULE, null, RetainedTable.OUTBOX_EVENT));
        expectValidationFailure(() -> new Records(MODULE, dataSource, null));
    }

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
