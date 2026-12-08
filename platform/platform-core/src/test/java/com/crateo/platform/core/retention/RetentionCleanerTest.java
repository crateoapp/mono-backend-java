package com.crateo.platform.core.retention;

import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/**
 * Tests {@code RetentionCleaner} without a database: its argument checks, that a database failure reaches
 * {@code RetentionJob}, and that it keeps its own copy of the tables. {@code RetentionIntegrationTest} covers the
 * deletes on MySQL.
 */
class RetentionCleanerTest {

    private static final String MODULE = "alpha";
    private static final String BLANK = "   ";
    private static final String NO_CONNECTION = "no connection";

    private final DataSource dataSource = mock(DataSource.class);
    private final Set<RetainedTable> tables = EnumSet.of(RetainedTable.OUTBOX_EVENT);
    private final RetentionProperties properties = RetentionTestFixtures.defaults();
    private final Clock clock = Clock.systemUTC();

    /**
     * Verifies the constructor rejects a blank module, no tables, and every {@code null} argument.
     */
    @Test
    void constructorRejectsInvalidArguments() {
        Set<RetainedTable> none = EnumSet.noneOf(RetainedTable.class);

        expectValidationFailure(() -> new RetentionCleaner(BLANK, dataSource, tables, properties, clock));
        expectValidationFailure(() -> new RetentionCleaner(MODULE, null, tables, properties, clock));
        expectValidationFailure(() -> new RetentionCleaner(MODULE, dataSource, null, properties, clock));
        expectValidationFailure(() -> new RetentionCleaner(MODULE, dataSource, none, properties, clock));
        expectValidationFailure(() -> new RetentionCleaner(MODULE, dataSource, tables, null, clock));
        expectValidationFailure(() -> new RetentionCleaner(MODULE, dataSource, tables, properties, null));
    }

    /**
     * Verifies the cleaner names its module, for the job's logs.
     */
    @Test
    void namesItsModule() {
        assertThat(new RetentionCleaner(MODULE, dataSource, tables, properties, clock).module()).isEqualTo(MODULE);
    }

    /**
     * Verifies a database failure reaches the caller as a {@code DataAccessException}, which {@code RetentionJob}
     * catches per module.
     *
     * @throws SQLException never; declared by the mocked {@code getConnection}
     */
    @Test
    void databaseFailureReachesCaller() throws SQLException {
        when(dataSource.getConnection()).thenThrow(new SQLException(NO_CONNECTION));
        RetentionCleaner cleaner = new RetentionCleaner(MODULE, dataSource, tables, properties, clock);

        assertThatThrownBy(cleaner::purge).isInstanceOf(DataAccessException.class);
    }

    /**
     * Verifies the cleaner copies the caller's tables: after the caller empties its set, a purge still works on the
     * copied table, so it still reaches the database (and fails there). Without the copy it would do nothing.
     *
     * @throws SQLException never; declared by the mocked {@code getConnection}
     */
    @Test
    void keepsOwnCopyOfTables() throws SQLException {
        Set<RetainedTable> callerTables = new HashSet<>(tables);
        RetentionCleaner cleaner = new RetentionCleaner(MODULE, dataSource, callerTables, properties, clock);
        callerTables.clear();
        when(dataSource.getConnection()).thenThrow(new SQLException(NO_CONNECTION));

        assertThatThrownBy(cleaner::purge).isInstanceOf(DataAccessException.class);
    }
}
