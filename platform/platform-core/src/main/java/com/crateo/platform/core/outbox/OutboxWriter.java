package com.crateo.platform.core.outbox;

import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.core.CoreConstants.MDC_TRACE_ID;
import static com.crateo.platform.core.outbox.OutboxConstants.FIELD_TOPIC;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_AGGREGATE_ID_LENGTH;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_AGGREGATE_TYPE_LENGTH;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_EVENT_TYPE_LENGTH;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_TOPIC_LENGTH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.contracts.event.EventEnvelope;
import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.core.persistence.ModuleTransactions;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.retention.AbstractRetainedRecords;
import com.crateo.platform.core.retention.RetainedTable;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes a module's domain events to its {@code outbox_event} table, inside the module's current transaction, so the
 * event exists if and only if the business change commits. Debezium then publishes each row to the topic it names;
 * application code never publishes domain events itself. One instance per producing module, built by
 * {@code OutboxFactory}; the SQL lives in {@code OutboxEventRepository}.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 */
@Validated
public class OutboxWriter extends AbstractRetainedRecords {

    private static final Logger log = LoggerFactory.getLogger(OutboxWriter.class);

    private final OutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final ObjectProvider<CurrentActor> currentActor;

    /**
     * Creates the writer for {@code module}; only {@code OutboxFactory} calls this.
     *
     * @param module                the module, e.g. {@code order}
     * @param dataSource            the module's pool, whose transaction every write must join
     * @param outboxEventRepository writes {@code outbox_event} on {@code dataSource}
     * @param jsonMapper            serialises the envelope
     * @param clock                 gives {@code occurredAt}
     * @param currentActor          gives {@code actorUserId}, when a {@code CurrentActor} bean exists
     */
    OutboxWriter(String module, DataSource dataSource, OutboxEventRepository outboxEventRepository,
                 JsonMapper jsonMapper, Clock clock, ObjectProvider<CurrentActor> currentActor) {
        super(module, dataSource, RetainedTable.OUTBOX_EVENT);
        this.outboxEventRepository = outboxEventRepository;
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
     * @throws ConstraintViolationException when {@code event} is null or {@code aggregateVersion} is negative
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when a field of {@code event} is
     *                                      blank or longer than its column
     * @throws IllegalStateException        when no transaction of this module is active, or no tenant is set
     */
    public UUID write(@NotNull DomainEvent event, @Min(MIN_AGGREGATE_VERSION) long aggregateVersion) {
        requireFitsColumns(event);
        ModuleTransactions.requireActive(module(), dataSource());
        OutboxRow row = rowOf(event, aggregateVersion);
        outboxEventRepository.insert(row.topic(), row.envelope(), row.payloadJson());
        logWritten(row, event);
        return row.envelope().eventId();
    }

    /**
     * Writes {@code events} to the outbox in one batch, in order, with the checks and envelope of {@code write}: each
     * event's fields must fit their columns, a transaction of this module must be active, and the rows commit or roll
     * back together with the caller's transaction. One round trip instead of one per event.
     *
     * @param events the events with their aggregates' versions, at least one
     * @return the new events' {@code eventId}s, in the order of {@code events}
     * @throws ConstraintViolationException when {@code events} is null or empty, or has a null item
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when a field of an event is blank or
     *                                      longer than its column
     * @throws IllegalStateException        when no transaction of this module is active, or no tenant is set
     */
    public List<UUID> writeAll(@NotEmpty List<@NotNull @Valid VersionedEvent> events) {
        events.forEach(versioned -> requireFitsColumns(versioned.event()));
        ModuleTransactions.requireActive(module(), dataSource());
        List<OutboxRow> rows = events.stream()
                .map(versioned -> rowOf(versioned.event(), versioned.aggregateVersion()))
                .toList();
        outboxEventRepository.insertAll(rows);
        IntStream.range(0, rows.size()).forEach(index -> logWritten(rows.get(index), events.get(index).event()));
        return rows.stream().map(row -> row.envelope().eventId()).toList();
    }

    /**
     * Wraps {@code event} in an {@code EventEnvelope} (fresh UUIDv7 {@code eventId}, the current tenant as
     * {@code businessId}, {@code occurredAt} from the clock, the current actor and trace ID when present) and
     * serialises it.
     *
     * @param event            the event
     * @param aggregateVersion the aggregate's version after the change
     * @return the row to insert
     */
    private OutboxRow rowOf(DomainEvent event, long aggregateVersion) {
        EventEnvelope<DomainEvent> envelope = EventEnvelope.wrap(event, TenantContext.current(), aggregateVersion,
                clock.instant(), actorUserId().orElse(null), traceId().orElse(null));
        return new OutboxRow(event.topic(), envelope, jsonMapper.writeValueAsString(envelope));
    }

    /**
     * Logs a written row at {@code DEBUG}.
     *
     * @param row   the row
     * @param event the event it holds
     */
    private void logWritten(OutboxRow row, DomainEvent event) {
        log.atDebug().setMessage("Wrote event {} ({}) for topic {} in {}")
                .addArgument(() -> row.envelope().eventId()).addArgument(event::eventType)
                .addArgument(event::topic).addArgument(this::module)
                .log();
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
