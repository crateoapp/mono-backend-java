package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_OUTBOX_EVENT_SQL;

import com.crateo.platform.contracts.event.EventEnvelope;
import com.crateo.platform.core.persistence.UuidBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Plain JDBC access to a module's {@code outbox_event} table. JDBC rather than JPA so the table needs no entity in each
 * module's persistence unit. The statement runs on the caller's transaction connection; {@code OutboxWriter} checks
 * that transaction first. Built with {@code new} by {@code OutboxFactory}, so its constraints are documentation only;
 * its one caller, {@code OutboxWriter}, is a validated bean that checks the event first.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code JdbcTemplate} through an accessor
 * and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
final class OutboxEventRepository {

    private final JdbcTemplate jdbc;

    /**
     * Creates the repository on the module's pool.
     *
     * @param jdbc runs the statement on the module's pool
     */
    OutboxEventRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Inserts {@code envelope} as one row. IDs are stored as {@code BINARY(16)}, and {@code created_at} is
     * {@code occurredAt} as a UTC wall-clock time, matching how every {@code DATETIME(6)} column stores time.
     *
     * @param topic       the topic Debezium routes the row to
     * @param envelope    the envelope, for the routing columns
     * @param payloadJson the envelope as JSON, stored as {@code payload}
     */
    void insert(@NotBlank String topic, @NotNull EventEnvelope<?> envelope, @NotBlank String payloadJson) {
        jdbc.update(INSERT_OUTBOX_EVENT_SQL, columnsOf(new OutboxRow(topic, envelope, payloadJson)));
    }

    /**
     * Inserts {@code rows} in one JDBC batch, which the driver sends as multi-row statements when the URL sets
     * {@code rewriteBatchedStatements=true}. Stored as {@code insert} stores one.
     *
     * @param rows the rows, at least one
     */
    void insertAll(@NotEmpty List<OutboxRow> rows) {
        jdbc.batchUpdate(INSERT_OUTBOX_EVENT_SQL, rows.stream().map(OutboxEventRepository::columnsOf).toList());
    }

    /**
     * Returns the statement arguments of {@code row}, in the order of the columns.
     *
     * @param row the row
     * @return the arguments
     */
    private static Object[] columnsOf(OutboxRow row) {
        EventEnvelope<?> envelope = row.envelope();
        return new Object[] {
                UuidBytes.toBytes(envelope.eventId()),
                UuidBytes.toBytes(envelope.businessId()),
                envelope.aggregateType(),
                envelope.aggregateId(),
                envelope.eventType(),
                row.topic(),
                row.payloadJson(),
                LocalDateTime.ofInstant(envelope.occurredAt(), ZoneOffset.UTC)
        };
    }
}
