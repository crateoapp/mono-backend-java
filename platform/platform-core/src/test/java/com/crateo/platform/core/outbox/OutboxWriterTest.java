package com.crateo.platform.core.outbox;

import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_TYPE;
import static com.crateo.platform.core.CoreConstants.MDC_TRACE_ID;
import static com.crateo.platform.core.outbox.OutboxConstants.FIELD_TOPIC;
import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_OUTBOX_EVENT_SQL;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_AGGREGATE_ID_LENGTH;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_AGGREGATE_TYPE_LENGTH;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_EVENT_TYPE_LENGTH;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_TOPIC_LENGTH;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.AGGREGATE_ID;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.AGGREGATE_TYPE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.CLOCK;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.COUNTED;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.EVENT_TYPE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.EVENT_VERSION;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.MODULE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.NOW;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.TOPIC;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.actorProvider;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.event;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static com.crateo.platform.core.testsupport.TestSupport.inTransactionOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.core.outbox.OutboxTestFixtures.StockCounted;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import com.crateo.platform.core.persistence.UuidBytes;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code OutboxWriter} without a database: the row it inserts and the envelope JSON, the optional actor and
 * trace ID, the transaction and tenant checks, and the event's column checks. Argument constraints run only through
 * the Spring proxy, so {@code OutboxFactoryContextTest} covers them. The writer uses a real
 * {@code OutboxEventRepository} over a {@code RecordingJdbcTemplate} in place of the database; {@code inTransactionOf}
 * sets the thread up as the module's transaction manager would.
 */
class OutboxWriterTest {

    private static final int EVENT_ID_ARG = 0;
    private static final int BUSINESS_ID_ARG = 1;
    private static final int AGGREGATE_TYPE_ARG = 2;
    private static final int AGGREGATE_ID_ARG = 3;
    private static final int EVENT_TYPE_ARG = 4;
    private static final int TOPIC_ARG = 5;
    private static final int PAYLOAD_ARG = 6;
    private static final int CREATED_AT_ARG = 7;
    private static final int ARG_COUNT = 8;
    private static final long AGGREGATE_VERSION = 3L;
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String BLANK = "   ";
    private static final String EVENT_ID = "eventId";
    private static final String EVENT_TYPE_JSON = "eventType";
    private static final String EVENT_VERSION_JSON = "eventVersion";
    private static final String BUSINESS_ID = "businessId";
    private static final String AGGREGATE_TYPE_JSON = "aggregateType";
    private static final String AGGREGATE_ID_JSON = "aggregateId";
    private static final String AGGREGATE_VERSION_JSON = "aggregateVersion";
    private static final String ACTOR_USER_ID = "actorUserId";
    private static final String TRACE_ID_JSON = "traceId";
    private static final String PAYLOAD = "payload";
    private static final String COUNTED_JSON = "counted";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final DataSource dataSource = mock(DataSource.class);
    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final TenantId tenant = TenantId.of(Ids.newId());

    /**
     * Clears the trace ID a test may have put in the logging context.
     */
    @AfterEach
    void clearTraceId() {
        MDC.remove(MDC_TRACE_ID);
    }

    /**
     * Verifies one row is inserted with the routing columns, the tenant, the event ID that {@code write} returns, and
     * {@code created_at} as the clock's instant in UTC.
     */
    @Test
    void insertsRowWithRoutingColumns() {
        UUID eventId = writeAsTenant(writer(null));

        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(INSERT_OUTBOX_EVENT_SQL);
        assertThat(update.args()).hasSize(ARG_COUNT);
        assertThat((byte[]) update.args().get(EVENT_ID_ARG)).containsExactly(UuidBytes.toBytes(eventId));
        assertThat((byte[]) update.args().get(BUSINESS_ID_ARG)).containsExactly(UuidBytes.toBytes(tenant.value()));
        assertThat(update.args().get(AGGREGATE_TYPE_ARG)).isEqualTo(AGGREGATE_TYPE);
        assertThat(update.args().get(AGGREGATE_ID_ARG)).isEqualTo(AGGREGATE_ID);
        assertThat(update.args().get(EVENT_TYPE_ARG)).isEqualTo(EVENT_TYPE);
        assertThat(update.args().get(TOPIC_ARG)).isEqualTo(TOPIC);
        assertThat(update.args().get(CREATED_AT_ARG)).isEqualTo(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies the stored payload is the whole envelope as JSON, including the event body.
     */
    @Test
    void payloadIsEnvelopeJson() {
        UUID eventId = writeAsTenant(writer(null));

        JsonNode envelope = storedEnvelope();
        assertThat(envelope.get(EVENT_ID).asString()).isEqualTo(eventId.toString());
        assertThat(envelope.get(EVENT_TYPE_JSON).asString()).isEqualTo(EVENT_TYPE);
        assertThat(envelope.get(EVENT_VERSION_JSON).asInt()).isEqualTo(EVENT_VERSION);
        assertThat(envelope.get(BUSINESS_ID).asString()).isEqualTo(tenant.toString());
        assertThat(envelope.get(AGGREGATE_TYPE_JSON).asString()).isEqualTo(AGGREGATE_TYPE);
        assertThat(envelope.get(AGGREGATE_ID_JSON).asString()).isEqualTo(AGGREGATE_ID);
        assertThat(envelope.get(AGGREGATE_VERSION_JSON).asLong()).isEqualTo(AGGREGATE_VERSION);
        assertThat(envelope.get(PAYLOAD).get(COUNTED_JSON).asLong()).isEqualTo(COUNTED);
    }

    /**
     * Verifies the actor and trace ID go into the envelope when both are known.
     */
    @Test
    void recordsActorAndTraceId() {
        UUID userId = Ids.newId();
        MDC.put(MDC_TRACE_ID, TRACE_ID);

        writeAsTenant(writer(() -> Optional.of(userId)));

        JsonNode envelope = storedEnvelope();
        assertThat(envelope.get(ACTOR_USER_ID).asString()).isEqualTo(userId.toString());
        assertThat(envelope.get(TRACE_ID_JSON).asString()).isEqualTo(TRACE_ID);
    }

    /**
     * Verifies the actor and trace ID are null with no {@code CurrentActor} bean and no trace ID.
     */
    @Test
    void omitsActorAndTraceIdWhenUnknown() {
        writeAsTenant(writer(null));

        assertActorAndTraceIdAreNull(storedEnvelope());
    }

    /**
     * Verifies the actor is null when the {@code CurrentActor} bean knows no user (system work), and a blank trace ID
     * counts as none.
     */
    @Test
    void omitsActorForSystemWorkAndBlankTraceId() {
        MDC.put(MDC_TRACE_ID, BLANK);

        writeAsTenant(writer(Optional::empty));

        assertActorAndTraceIdAreNull(storedEnvelope());
    }

    /**
     * Verifies each call gets a fresh event ID.
     */
    @Test
    void eachWriteGetsNewEventId() {
        OutboxWriter outboxWriter = writer(null);

        assertThat(writeAsTenant(outboxWriter)).isNotEqualTo(writeAsTenant(outboxWriter));
        assertThat(jdbc.updates()).hasSize(2);
    }

    /**
     * Verifies {@code writeAll} inserts one row per event, in order, each with its own aggregate version and a fresh
     * event ID, and returns the IDs in that order.
     */
    @Test
    void writeAllInsertsOneRowPerEventInOrder() {
        OutboxWriter outboxWriter = writer(null);

        List<UUID> ids = inTransactionOf(dataSource, () -> TenantContext.callAs(tenant, () -> outboxWriter.writeAll(
                List.of(new VersionedEvent(event(), AGGREGATE_VERSION), new VersionedEvent(event(),
                        AGGREGATE_VERSION + 1)))));

        assertThat(ids).hasSize(2).doesNotHaveDuplicates();
        List<Update> updates = jdbc.updates();
        assertThat(updates).hasSize(2)
                .allSatisfy(update -> assertThat(update.sql()).isEqualTo(INSERT_OUTBOX_EVENT_SQL));
        assertThat((byte[]) updates.getFirst().args().get(EVENT_ID_ARG))
                .containsExactly(UuidBytes.toBytes(ids.getFirst()));
        assertThat((byte[]) updates.getLast().args().get(EVENT_ID_ARG))
                .containsExactly(UuidBytes.toBytes(ids.getLast()));
        assertThat(envelopeAt(updates.getFirst()).get(AGGREGATE_VERSION_JSON).asLong()).isEqualTo(AGGREGATE_VERSION);
        assertThat(envelopeAt(updates.getLast()).get(AGGREGATE_VERSION_JSON).asLong())
                .isEqualTo(AGGREGATE_VERSION + 1);
    }

    /**
     * Verifies {@code writeAll} with one event that does not fit its column in the middle is rejected before any
     * row is inserted, naming the field.
     */
    @Test
    void writeAllRejectsABadEventBeforeInsertingAny() {
        OutboxWriter outboxWriter = writer(null);
        StockCounted invalid = new StockCounted(BLANK, EVENT_TYPE, AGGREGATE_TYPE, AGGREGATE_ID, COUNTED);
        List<VersionedEvent> events = List.of(new VersionedEvent(event(), AGGREGATE_VERSION),
                new VersionedEvent(invalid, AGGREGATE_VERSION), new VersionedEvent(event(), AGGREGATE_VERSION));

        assertThatThrownBy(() -> inTransactionOf(dataSource,
                () -> TenantContext.callAs(tenant, () -> outboxWriter.writeAll(events))))
                .hasMessageContaining(FIELD_TOPIC);
        assertThat(jdbc.updates()).isEmpty();
    }

    /**
     * Verifies {@code writeAll} with no transaction of the module is refused, and nothing is inserted.
     */
    @Test
    void writeAllRefusesWithoutTransaction() {
        OutboxWriter outboxWriter = writer(null);
        List<VersionedEvent> events = List.of(new VersionedEvent(event(), AGGREGATE_VERSION));

        expectNoModuleTransaction(() -> TenantContext.runAs(tenant, () -> outboxWriter.writeAll(events)));
    }

    /**
     * Verifies {@code writeAll} with no tenant scope is refused, and nothing is inserted.
     */
    @Test
    void writeAllRefusesWithoutTenant() {
        OutboxWriter outboxWriter = writer(null);
        List<VersionedEvent> events = List.of(new VersionedEvent(event(), AGGREGATE_VERSION));

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> outboxWriter.writeAll(events)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.updates()).isEmpty();
    }

    /**
     * Verifies a write with no transaction is refused, naming the module, and nothing is inserted.
     */
    @Test
    void refusesWriteWithoutTransaction() {
        OutboxWriter outboxWriter = writer(null);

        expectNoModuleTransaction(() -> TenantContext.runAs(tenant,
                () -> outboxWriter.write(event(), AGGREGATE_VERSION)));
    }

    /**
     * Verifies a write inside another module's transaction is refused: the transaction is bound to another pool.
     */
    @Test
    void refusesWriteInAnotherModulesTransaction() {
        OutboxWriter outboxWriter = writer(null);

        expectNoModuleTransaction(() -> inTransactionOf(mock(DataSource.class), () -> TenantContext.callAs(tenant,
                () -> outboxWriter.write(event(), AGGREGATE_VERSION))));
    }

    /**
     * Verifies a write is refused when the pool is bound but no real transaction is active, as with
     * {@code SUPPORTS} propagation.
     */
    @Test
    void refusesWriteWithResourceButNoActualTransaction() {
        OutboxWriter outboxWriter = writer(null);
        TransactionSynchronizationManager.bindResource(dataSource, new Object());
        try {
            expectNoModuleTransaction(() -> TenantContext.runAs(tenant,
                    () -> outboxWriter.write(event(), AGGREGATE_VERSION)));
        } finally {
            TransactionSynchronizationManager.unbindResource(dataSource);
        }
    }

    /**
     * Verifies a write with no tenant scope is refused and nothing is inserted.
     */
    @Test
    void refusesWriteWithoutTenant() {
        OutboxWriter outboxWriter = writer(null);

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> outboxWriter.write(event(), AGGREGATE_VERSION)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.updates()).isEmpty();
    }

    /**
     * Verifies a write in a system scope is refused: every event belongs to one business.
     */
    @Test
    void refusesWriteAsSystem() {
        OutboxWriter outboxWriter = writer(null);

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> TenantContext.callAsSystem(
                () -> outboxWriter.write(event(), AGGREGATE_VERSION))))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.updates()).isEmpty();
    }

    /**
     * Verifies an event whose stored field is blank or longer than its column is rejected before the transaction
     * check, naming the field.
     *
     * @param invalid the event with one bad field
     * @param field   the name of that field
     */
    @ParameterizedTest
    @MethodSource("eventsThatDoNotFit")
    void rejectsFieldThatDoesNotFitItsColumn(StockCounted invalid, String field) {
        OutboxWriter outboxWriter = writer(null);

        expectValidationFailure(() -> outboxWriter.write(invalid, AGGREGATE_VERSION));
        assertThatThrownBy(() -> outboxWriter.write(invalid, AGGREGATE_VERSION)).hasMessageContaining(field);
    }

    /**
     * Returns events with exactly one field blank or one character too long, with that field's name.
     *
     * @return the arguments
     */
    static Stream<Arguments> eventsThatDoNotFit() {
        return Stream.of(
                Arguments.of(new StockCounted(BLANK, EVENT_TYPE, AGGREGATE_TYPE, AGGREGATE_ID, COUNTED), FIELD_TOPIC),
                Arguments.of(new StockCounted(tooLong(MAX_TOPIC_LENGTH), EVENT_TYPE, AGGREGATE_TYPE, AGGREGATE_ID,
                        COUNTED), FIELD_TOPIC),
                Arguments.of(new StockCounted(TOPIC, BLANK, AGGREGATE_TYPE, AGGREGATE_ID, COUNTED), FIELD_EVENT_TYPE),
                Arguments.of(new StockCounted(TOPIC, tooLong(MAX_EVENT_TYPE_LENGTH), AGGREGATE_TYPE, AGGREGATE_ID,
                        COUNTED), FIELD_EVENT_TYPE),
                Arguments.of(new StockCounted(TOPIC, EVENT_TYPE, BLANK, AGGREGATE_ID, COUNTED), FIELD_AGGREGATE_TYPE),
                Arguments.of(new StockCounted(TOPIC, EVENT_TYPE, tooLong(MAX_AGGREGATE_TYPE_LENGTH), AGGREGATE_ID,
                        COUNTED), FIELD_AGGREGATE_TYPE),
                Arguments.of(new StockCounted(TOPIC, EVENT_TYPE, AGGREGATE_TYPE, BLANK, COUNTED), FIELD_AGGREGATE_ID),
                Arguments.of(new StockCounted(TOPIC, EVENT_TYPE, AGGREGATE_TYPE, tooLong(MAX_AGGREGATE_ID_LENGTH),
                        COUNTED), FIELD_AGGREGATE_ID));
    }

    /**
     * Returns a string one character longer than {@code maxLength}.
     *
     * @param maxLength the column size
     * @return the string
     */
    private static String tooLong(int maxLength) {
        return StringUtils.repeat('x', maxLength + 1);
    }

    /**
     * Returns a writer on this test's pool and template, with {@code currentActor} as the {@code CurrentActor} bean.
     *
     * @param currentActor the actor bean, or {@code null} for none
     * @return the writer
     */
    private OutboxWriter writer(@Nullable CurrentActor currentActor) {
        return new OutboxWriter(MODULE, dataSource, new OutboxEventRepository(jdbc), jsonMapper, CLOCK,
                actorProvider(currentActor));
    }

    /**
     * Writes the sample event as this test's tenant inside a transaction of the module.
     *
     * @param outboxWriter the writer
     * @return the event ID
     */
    private UUID writeAsTenant(OutboxWriter outboxWriter) {
        return inTransactionOf(dataSource, () -> TenantContext.callAs(tenant,
                () -> outboxWriter.write(event(), AGGREGATE_VERSION)));
    }

    /**
     * Parses the payload of the only recorded insert.
     *
     * @return the envelope JSON
     */
    private JsonNode storedEnvelope() {
        List<@Nullable Object> args = jdbc.single().args();
        return jsonMapper.readTree((String) args.get(PAYLOAD_ARG));
    }

    /**
     * Parses the payload of {@code update}.
     *
     * @param update a recorded insert
     * @return the envelope JSON
     */
    private JsonNode envelopeAt(Update update) {
        return jsonMapper.readTree((String) update.args().get(PAYLOAD_ARG));
    }

    /**
     * Asserts the envelope's actor and trace ID are JSON {@code null} or absent.
     *
     * @param envelope the envelope JSON
     */
    private static void assertActorAndTraceIdAreNull(JsonNode envelope) {
        assertThat(envelope.path(ACTOR_USER_ID).isNull() || envelope.path(ACTOR_USER_ID).isMissingNode()).isTrue();
        assertThat(envelope.path(TRACE_ID_JSON).isNull() || envelope.path(TRACE_ID_JSON).isMissingNode()).isTrue();
    }

    /**
     * Asserts {@code call} is refused for lacking a transaction of the module, and nothing was inserted.
     *
     * @param call the write
     */
    private void expectNoModuleTransaction(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
        assertThat(jdbc.updates()).isEmpty();
    }
}
