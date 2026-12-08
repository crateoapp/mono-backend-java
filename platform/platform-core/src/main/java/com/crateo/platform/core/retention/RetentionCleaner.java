package com.crateo.platform.core.retention;

import static com.crateo.platform.core.CoreConstants.FIELD_CLOCK;
import static com.crateo.platform.core.CoreConstants.FIELD_DATA_SOURCE;
import static com.crateo.platform.core.CoreConstants.FIELD_MODULE;
import static com.crateo.platform.core.CoreConstants.FIELD_PROPERTIES;
import static com.crateo.platform.core.CoreConstants.FIELD_TABLES;
import static com.crateo.platform.core.CoreConstants.MIN_RETAINED_TABLES;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Deletes one module's expired platform records, so {@code outbox_event}, {@code processed_event} and
 * {@code idempotency_record} stop growing without limit. {@code RetentionJob} calls it, and {@code CronJobRegistry}'s
 * Redis lock lets one instance at a time run that job; a second run would be harmless anyway, since it finds nothing
 * old left to delete.
 *
 * <p>Gentle on live traffic: rows go oldest first along the time column's index, a batch at a time, up to a cap per
 * table per run. Each batch runs outside any transaction, so the pool's autocommit commits it on its own and its locks
 * are short. Every deleted row is days old, while new rows are written at the other end of the index, so the deletes
 * never block inserts. Built with {@code new}, so its constraints are documentation and the {@code Guards} checks
 * enforce them.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code JdbcTemplate} and settings through
 * accessors and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
public class RetentionCleaner {

    private static final Logger log = LoggerFactory.getLogger(RetentionCleaner.class);

    private final String module;
    private final JdbcTemplate jdbc;
    private final Set<RetainedTable> tables;
    private final RetentionProperties properties;
    private final Clock clock;

    /**
     * Creates the cleaner for {@code module}.
     *
     * @param module     the module, e.g. {@code order}
     * @param dataSource the module's pool
     * @param tables     the retained tables the module has
     * @param properties how long rows are kept and how they are deleted
     * @param clock      gives the time the cutoffs count back from
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank, {@code tables} is
     *                         empty, or any other argument is null
     */
    public RetentionCleaner(
        @NotBlank String module, @NotNull DataSource dataSource, @NotEmpty Set<RetainedTable> tables,
        @NotNull RetentionProperties properties, @NotNull Clock clock
    ) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNonNull(dataSource, FIELD_DATA_SOURCE);
        Guards.requireNonNull(tables, FIELD_TABLES);
        Guards.requireAtLeast(tables.size(), MIN_RETAINED_TABLES, FIELD_TABLES);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        this.module = module;
        this.jdbc = new JdbcTemplate(dataSource);
        this.tables = Collections.unmodifiableSet(EnumSet.copyOf(tables));
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Returns the module this cleaner works on.
     *
     * @return the module name
     */
    public String module() {
        return module;
    }

    /**
     * Returns the tables this cleaner deletes from.
     *
     * @return the tables, unmodifiable
     */
    public Set<RetainedTable> tables() {
        return tables;
    }

    /**
     * Deletes each table's rows older than its retention, counted back from one reading of the clock.
     *
     * @return the rows deleted per table, unmodifiable
     * @throws org.springframework.dao.DataAccessException when the database fails; batches already deleted stay
     *                                                     deleted
     */
    public Map<RetainedTable, Integer> purge() {
        Instant now = clock.instant();
        Map<RetainedTable, Integer> deleted = new EnumMap<>(RetainedTable.class);
        for (RetainedTable table : tables) {
            deleted.put(table, deleteExpired(table, now.minus(properties.retentionOf(table))));
        }
        return Collections.unmodifiableMap(deleted);
    }

    /**
     * Deletes {@code table}'s rows older than {@code cutoff}, a batch at a time, until a batch comes back short or the
     * run's cap is reached. Each batch commits on its own.
     *
     * @param table  the table
     * @param cutoff rows written before this are deleted
     * @return the rows deleted
     * @throws org.springframework.dao.DataAccessException when a delete fails
     */
    private int deleteExpired(RetainedTable table, Instant cutoff) {
        String sql = table.deleteExpiredSql();
        LocalDateTime cutoffUtc = LocalDateTime.ofInstant(cutoff, ZoneOffset.UTC);
        int batchSize = properties.batchSize();
        int total = 0;
        for (int batch = 0; batch < properties.maxBatchesPerRun(); batch++) {
            int rows = jdbc.update(sql, cutoffUtc, batchSize);
            total += rows;
            if (rows < batchSize) {
                log.info("Deleted {} expired rows from {}.{}", total, module, table.tableName());
                return total;
            }
        }
        log.warn("Deleted {} expired rows from {}.{} and stopped at the cap; the rest go on the next run", total,
                module, table.tableName());
        return total;
    }
}
