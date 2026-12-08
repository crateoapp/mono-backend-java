package com.crateo.platform.core.outbox;

import static com.crateo.platform.contracts.Constants.FIELD_AGGREGATE_ID;
import static com.crateo.platform.contracts.Constants.FIELD_AGGREGATE_TYPE;
import static com.crateo.platform.contracts.Constants.FIELD_EVENT_TYPE;
import static com.crateo.platform.contracts.Constants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.CoreConstants.FIELD_CLOCK;
import static com.crateo.platform.core.CoreConstants.FIELD_CURRENT_ACTOR;
import static com.crateo.platform.core.CoreConstants.FIELD_DATA_SOURCE;
import static com.crateo.platform.core.CoreConstants.FIELD_EVENT;
import static com.crateo.platform.core.CoreConstants.FIELD_JDBC;
import static com.crateo.platform.core.CoreConstants.FIELD_JSON_MAPPER;
import static com.crateo.platform.core.CoreConstants.FIELD_MODULE;
import static com.crateo.platform.core.CoreConstants.FIELD_TOPIC;
import static com.crateo.platform.core.CoreConstants.INSERT_OUTBOX_EVENT_SQL;
import static com.crateo.platform.core.CoreConstants.MAX_AGGREGATE_ID_LENGTH;
import static com.crateo.platform.core.CoreConstants.MAX_AGGREGATE_TYPE_LENGTH;
import static com.crateo.platform.core.CoreConstants.MAX_EVENT_TYPE_LENGTH;
import static com.crateo.platform.core.CoreConstants.MAX_TOPIC_LENGTH;
import static com.crateo.platform.core.CoreConstants.MDC_TRACE_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.contracts.event.EventEnvelope;
import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.core.persistence.UuidBytes;
import com.crateo.platform.core.tenant.TenantContext;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes a module's domain events to its {@code outbox_event} table, inside the module's current transaction, so the
 * event exists if and only if the business change commits. Debezium then publishes each row to the topic it names;
 * application code never publishes domain events itself. One instance per producing module, built by
 * {@code OutboxFactory}.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 * The constructor is called with {@code new}, so its constraints are documentation and the {@code Guards} checks
 * enforce them.
 */
@Validated
public class OutboxWriter {

    private final String module;
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final ObjectProvider<CurrentActor> currentActor;

    /**
     * Creates the writer for {@code module}.
     *
     * @param module       the module, e.g. {@code order}
     * @param dataSource   the module's pool, whose transaction every write must join
     * @param jdbc         runs the insert on {@code dataSource}
     * @param jsonMapper   serialises the envelope
     * @param clock        gives {@code occurredAt}
     * @param currentActor gives {@code actorUserId}, when a {@code CurrentActor} bean exists
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank or any other argument
     *                         is null
     */
    public OutboxWriter(@NotBlank String module, @NotNull DataSource dataSource, @NotNull JdbcTemplate jdbc,
                        @NotNull JsonMapper jsonMapper, @NotNull Clock clock,
                        @NotNull ObjectProvider<CurrentActor> currentActor) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNonNull(dataSource, FIELD_DATA_SOURCE);
        Guards.requireNonNull(jdbc, FIELD_JDBC);
        Guards.requireNonNull(jsonMapper, FIELD_JSON_MAPPER);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        Guards.requireNonNull(currentActor, FIELD_CURRENT_ACTOR);
        this.module = module;
        this.dataSource = dataSource;
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.currentActor = currentActor;
    }

    /**
     * Writes {@code event} to the outbox: checks the event's fields fit their columns and that a transaction of this
     * module is active, wraps the event in an {@code EventEnvelope} (fresh UUIDv7 {@code eventId}, the current
     * tenant as {@code businessId}, {@code occurredAt} from the clock, the current actor and trace ID when present)
     * and inserts it as one row. The row commits or rolls back with the caller's transaction.
     *
     * @param event            the event; its {@code topic()} and aggregate fields route and key the Kafka message
     * @param aggregateVersion the aggregate's version after the change
     * @return the new event's {@code eventId}
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code event} is null, a field is blank
     *                               or longer than its column, or {@code aggregateVersion} is negative
     * @throws IllegalStateException when no transaction of this module is active, or no tenant is set
     */
    public UUID write(@NotNull DomainEvent event, @Min(MIN_AGGREGATE_VERSION) long aggregateVersion) {
        Guards.requireNonNull(event, FIELD_EVENT);
        requireFitsColumns(event);
        ModuleTransactions.requireActive(module, dataSource);
        EventEnvelope<DomainEvent> envelope = EventEnvelope.wrap(event, TenantContext.current(), aggregateVersion,
                clock.instant(), actorUserId().orElse(null), traceId().orElse(null));
        insert(event.topic(), envelope);
        return envelope.eventId();
    }

    /**
     * Checks that each field stored in its own column is present and fits it, so a bad event fails with a clear
     * message instead of a database error.
     *
     * @param event the event
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a field is blank or too long
     */
    private static void requireFitsColumns(DomainEvent event) {
        requireFits(event.topic(), MAX_TOPIC_LENGTH, FIELD_TOPIC);
        requireFits(event.eventType(), MAX_EVENT_TYPE_LENGTH, FIELD_EVENT_TYPE);
        requireFits(event.aggregateType(), MAX_AGGREGATE_TYPE_LENGTH, FIELD_AGGREGATE_TYPE);
        requireFits(event.aggregateId(), MAX_AGGREGATE_ID_LENGTH, FIELD_AGGREGATE_ID);
    }

    /**
     * Checks that {@code value} is not blank and at most {@code maxLength} characters long.
     *
     * @param value     the value
     * @param maxLength the column size
     * @param name      the field name, for the message
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is blank or too long
     */
    private static void requireFits(String value, int maxLength, String name) {
        Guards.requireNotBlank(value, name);
        Guards.requireMaxLength(value, maxLength, name);
    }

    /**
     * Inserts {@code envelope} as one {@code outbox_event} row on the transaction's connection. {@code created_at} is
     * {@code occurredAt} as a UTC wall-clock time, matching how every {@code DATETIME(6)} column stores time.
     *
     * @param topic    the topic Debezium routes the row to
     * @param envelope the envelope, also stored whole as {@code payload}
     */
    private void insert(String topic, EventEnvelope<DomainEvent> envelope) {
        jdbc.update(INSERT_OUTBOX_EVENT_SQL,
                UuidBytes.toBytes(envelope.eventId()),
                UuidBytes.toBytes(envelope.businessId()),
                envelope.aggregateType(),
                envelope.aggregateId(),
                envelope.eventType(),
                topic,
                jsonMapper.writeValueAsString(envelope),
                LocalDateTime.ofInstant(envelope.occurredAt(), ZoneOffset.UTC));
    }

    /**
     * Returns the user the current work is done for, if a {@code CurrentActor} bean exists and knows one.
     *
     * @return the user ID, or empty for system work
     */
    private Optional<UUID> actorUserId() {
        return Optional.ofNullable(currentActor.getIfAvailable()).flatMap(CurrentActor::userId);
    }

    /**
     * Returns the current trace ID from the logging context. {@code MDC.get} is unannotated and returns
     * {@code null} when tracing is off, hence the {@code Optional}.
     *
     * @return the trace ID, or empty when tracing is off
     */
    private static Optional<String> traceId() {
        return Optional.ofNullable(MDC.get(MDC_TRACE_ID)).filter(StringUtils::isNotBlank);
    }
}
