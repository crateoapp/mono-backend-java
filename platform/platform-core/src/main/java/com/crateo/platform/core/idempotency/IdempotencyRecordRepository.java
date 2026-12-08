package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.CoreConstants.FIELD_JDBC;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.COLUMN_REQUEST_HASH;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.COLUMN_RESPONSE;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.INSERT_IDEMPOTENCY_RECORD_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.SELECT_IDEMPOTENCY_RECORD_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.UPDATE_IDEMPOTENCY_RESPONSE_SQL;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

/**
 * Plain JDBC access to a module's {@code idempotency_record} table. JDBC rather than JPA because a duplicate claim must
 * leave the transaction usable for reading the existing record: MySQL rolls back only the failed statement, whereas
 * Hibernate would mark the whole transaction rollback-only. Every statement uses the primary key. Built with
 * {@code new} by {@code IdempotencyFactory}, so its constraints are documentation and the {@code Guards} checks
 * enforce them.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code JdbcTemplate} through an accessor
 * and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
final class IdempotencyRecordRepository {

    /** Maps a row of {@code SELECT_IDEMPOTENCY_RECORD_SQL}; typed so {@code query} returns non-null elements. */
    private static final RowMapper<StoredRecord> STORED_RECORD_MAPPER = IdempotencyRecordRepository::toStoredRecord;

    private final JdbcTemplate jdbc;

    /**
     * Creates the repository on the module's pool.
     *
     * @param jdbc runs the statements on the module's pool
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code jdbc} is null
     */
    IdempotencyRecordRepository(@NotNull JdbcTemplate jdbc) {
        Guards.requireNonNull(jdbc, FIELD_JDBC);
        this.jdbc = jdbc;
    }

    /**
     * Inserts the record without a response. A duplicate primary key means the key was used before: if that call's
     * transaction is still open, MySQL makes this insert wait for it, so a committed record is always there to read.
     *
     * @param id          the record's key
     * @param requestHash the request's hash
     * @param createdAt   when the record was claimed, stored as a UTC wall-clock time
     * @return {@code true} when this call claimed the record, {@code false} when it already existed
     */
    boolean claim(@NotNull RecordId id, @NotNull byte[] requestHash, @NotNull Instant createdAt) {
        try {
            jdbc.update(INSERT_IDEMPOTENCY_RECORD_SQL, id.businessId(), id.operation(), id.key().value(), requestHash,
                    LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC));
            return true;
        } catch (DuplicateKeyException duplicate) {
            return false;
        }
    }

    /**
     * Stores {@code responseJson} as the record's response.
     *
     * @param id           the record's key
     * @param responseJson the first result as JSON
     */
    void storeResponse(@NotNull RecordId id, @NotBlank String responseJson) {
        jdbc.update(UPDATE_IDEMPOTENCY_RESPONSE_SQL, responseJson, id.businessId(), id.operation(), id.key().value());
    }

    /**
     * Reads the existing record.
     *
     * @param id the record's key
     * @return its request hash and response
     * @throws IncorrectResultSizeDataAccessException when no record exists for {@code id}
     */
    StoredRecord find(@NotNull RecordId id) {
        return DataAccessUtils.requiredSingleResult(jdbc.query(SELECT_IDEMPOTENCY_RECORD_SQL,
                STORED_RECORD_MAPPER, id.businessId(), id.operation(), id.key().value()));
    }

    /**
     * Maps a row of {@code SELECT_IDEMPOTENCY_RECORD_SQL}.
     *
     * @param row    the row
     * @param rowNum the row's number, unused
     * @return the stored hash and response
     * @throws SQLException when a column cannot be read
     */
    private static StoredRecord toStoredRecord(ResultSet row, int rowNum) throws SQLException {
        return new StoredRecord(row.getBytes(COLUMN_REQUEST_HASH), row.getString(COLUMN_RESPONSE));
    }
}
