package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.CoreConstants.FIELD_JDBC;
import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_OUTBOX_EVENT_SQL;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.EventEnvelope;
import com.crateo.platform.core.persistence.UuidBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Plain JDBC access to a module's {@code outbox_event} table. JDBC rather than JPA so the table needs no entity in each
 * module's persistence unit. The statement runs on the caller's transaction connection; {@code OutboxWriter} checks
 * that transaction first. Built with {@code new} by {@code OutboxFactory}, so its constraints are documentation and
 * the {@code Guards} checks enforce them.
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
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code jdbc} is null
     */
    OutboxEventRepository(@NotNull JdbcTemplate jdbc) {
        Guards.requireNonNull(jdbc, FIELD_JDBC);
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
        jdbc.update(INSERT_OUTBOX_EVENT_SQL,
                UuidBytes.toBytes(envelope.eventId()),
                UuidBytes.toBytes(envelope.businessId()),
                envelope.aggregateType(),
                envelope.aggregateId(),
                envelope.eventType(),
                topic,
                payloadJson,
                LocalDateTime.ofInstant(envelope.occurredAt(), ZoneOffset.UTC));
    }
}
