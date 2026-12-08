package com.crateo.platform.contracts.event;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_OCCURRED_AT;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_PAYLOAD;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.MIN_EVENT_VERSION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Unit tests for {@code EventEnvelope}: required fields, version minimums, optional actor and trace, and
 * {@code wrap} copying the event's metadata and the tenant.
 */
class EventEnvelopeTest {

    private static final String MODULE = "order";
    private static final String EVENT = "invoice-issued";
    private static final String EVENT_TYPE = "InvoiceIssued";
    private static final String AGGREGATE_TYPE = "Invoice";
    private static final String AGGREGATE_ID = "0190b1f2-7c3a-7000-8000-000000000001";
    private static final long AGGREGATE_VERSION = 3L;
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-06T09:30:00Z");
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID ACTOR_USER_ID = Ids.newId();
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String PAYLOAD = "payload";
    private static final String BLANK = " ";
    private static final int UUID_VERSION_7 = 7;

    /**
     * A sample domain event, as a module's {@code -api} would declare it.
     *
     * @param aggregateId the invoice ID
     */
    private record InvoiceIssued(String aggregateId) implements DomainEvent {

        @Override
        public String eventType() {
            return EVENT_TYPE;
        }

        @Override
        public int eventVersion() {
            return MIN_EVENT_VERSION;
        }

        @Override
        public String aggregateType() {
            return AGGREGATE_TYPE;
        }

        @Override
        public String topic() {
            return Topics.name(MODULE, EVENT, MIN_EVENT_VERSION);
        }
    }

    /**
     * Mutable constructor arguments that start valid, so each case changes exactly one of them.
     */
    private static final class EnvelopeArgs {
        private UUID eventId = Ids.newId();
        private String eventType = EVENT_TYPE;
        private int eventVersion = MIN_EVENT_VERSION;
        private Instant occurredAt = OCCURRED_AT;
        private UUID businessId = BUSINESS_ID;
        private String aggregateType = AGGREGATE_TYPE;
        private String aggregateId = AGGREGATE_ID;
        private long aggregateVersion = MIN_AGGREGATE_VERSION;
        private Object payload = PAYLOAD;

        /**
         * Builds the envelope from the current arguments, with no actor and no trace.
         *
         * @return the envelope
         */
        private EventEnvelope<Object> build() {
            return new EventEnvelope<>(eventId, eventType, eventVersion, occurredAt, businessId, aggregateType,
                    aggregateId, aggregateVersion, null, null, payload);
        }
    }

    /**
     * Verifies a valid envelope keeps every field and allows a {@code null} actor and trace.
     */
    @Test
    void keepsFieldsAndAllowsMissingActorAndTrace() {
        EnvelopeArgs args = new EnvelopeArgs();

        EventEnvelope<Object> envelope = args.build();

        assertThat(envelope.eventId()).isEqualTo(args.eventId);
        assertThat(envelope.eventType()).isEqualTo(EVENT_TYPE);
        assertThat(envelope.eventVersion()).isEqualTo(MIN_EVENT_VERSION);
        assertThat(envelope.occurredAt()).isEqualTo(OCCURRED_AT);
        assertThat(envelope.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(envelope.aggregateType()).isEqualTo(AGGREGATE_TYPE);
        assertThat(envelope.aggregateId()).isEqualTo(AGGREGATE_ID);
        assertThat(envelope.aggregateVersion()).isEqualTo(MIN_AGGREGATE_VERSION);
        assertThat(envelope.actorUserId()).isNull();
        assertThat(envelope.traceId()).isNull();
        assertThat(envelope.payload()).isEqualTo(PAYLOAD);
    }

    /**
     * Verifies each missing or out-of-range field is rejected with its own detail.
     *
     * @param change the change that makes one argument invalid
     * @param detail the expected detail
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidArguments")
    void rejectsInvalidField(Consumer<EnvelopeArgs> change, String detail) {
        EnvelopeArgs args = new EnvelopeArgs();
        change.accept(args);

        assertValidationFailure(args::build, detail);
    }

    /**
     * Lists one invalid change per field with the detail it must produce.
     *
     * @return named changes and expected details
     */
    static Stream<Arguments> invalidArguments() {
        return Stream.of(
                invalid("null eventId", args -> args.eventId = null, String.format(MSG_REQUIRED, FIELD_EVENT_ID)),
                invalid("null eventType", args -> args.eventType = null, String.format(MSG_BLANK, FIELD_EVENT_TYPE)),
                invalid("blank eventType", args -> args.eventType = BLANK, String.format(MSG_BLANK, FIELD_EVENT_TYPE)),
                invalid("eventVersion below minimum", args -> args.eventVersion = MIN_EVENT_VERSION - 1,
                        String.format(MSG_AT_LEAST, FIELD_EVENT_VERSION, MIN_EVENT_VERSION, MIN_EVENT_VERSION - 1)),
                invalid("null occurredAt", args -> args.occurredAt = null,
                        String.format(MSG_REQUIRED, FIELD_OCCURRED_AT)),
                invalid("null businessId", args -> args.businessId = null,
                        String.format(MSG_REQUIRED, FIELD_BUSINESS_ID)),
                invalid("blank aggregateType", args -> args.aggregateType = BLANK,
                        String.format(MSG_BLANK, FIELD_AGGREGATE_TYPE)),
                invalid("blank aggregateId", args -> args.aggregateId = BLANK,
                        String.format(MSG_BLANK, FIELD_AGGREGATE_ID)),
                invalid("aggregateVersion below minimum", args -> args.aggregateVersion = MIN_AGGREGATE_VERSION - 1,
                        String.format(MSG_AT_LEAST, FIELD_AGGREGATE_VERSION, MIN_AGGREGATE_VERSION,
                                MIN_AGGREGATE_VERSION - 1)),
                invalid("null payload", args -> args.payload = null, String.format(MSG_REQUIRED, FIELD_PAYLOAD)));
    }

    /**
     * Builds one named invalid case.
     *
     * @param name   the case name shown in the test report
     * @param change the change that makes one argument invalid
     * @param detail the expected detail
     * @return the test arguments
     */
    private static Arguments invalid(String name, Consumer<EnvelopeArgs> change, String detail) {
        return Arguments.of(Named.of(name, change), detail);
    }

    /**
     * Verifies {@code wrap} copies the event's metadata, the tenant, actor and trace, and assigns a UUIDv7 event ID.
     */
    @Test
    void wrapCopiesEventMetadataAndTenant() {
        InvoiceIssued event = new InvoiceIssued(AGGREGATE_ID);

        EventEnvelope<InvoiceIssued> envelope = EventEnvelope.wrap(event, TenantId.of(BUSINESS_ID),
                AGGREGATE_VERSION, OCCURRED_AT, ACTOR_USER_ID, TRACE_ID);

        assertThat(envelope.eventId().version()).isEqualTo(UUID_VERSION_7);
        assertThat(envelope.eventType()).isEqualTo(EVENT_TYPE);
        assertThat(envelope.eventVersion()).isEqualTo(MIN_EVENT_VERSION);
        assertThat(envelope.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(envelope.aggregateType()).isEqualTo(AGGREGATE_TYPE);
        assertThat(envelope.aggregateId()).isEqualTo(AGGREGATE_ID);
        assertThat(envelope.aggregateVersion()).isEqualTo(AGGREGATE_VERSION);
        assertThat(envelope.occurredAt()).isEqualTo(OCCURRED_AT);
        assertThat(envelope.actorUserId()).isEqualTo(ACTOR_USER_ID);
        assertThat(envelope.traceId()).isEqualTo(TRACE_ID);
        assertThat(envelope.payload()).isSameAs(event);
    }

    /**
     * Verifies wrapping the same event twice yields two distinct event IDs.
     */
    @Test
    void wrapAssignsNewEventIdEachTime() {
        InvoiceIssued event = new InvoiceIssued(AGGREGATE_ID);
        TenantId tenant = TenantId.of(BUSINESS_ID);

        UUID first = EventEnvelope.wrap(event, tenant, AGGREGATE_VERSION, OCCURRED_AT, null, null).eventId();
        UUID second = EventEnvelope.wrap(event, tenant, AGGREGATE_VERSION, OCCURRED_AT, null, null).eventId();

        assertThat(first).isNotEqualTo(second);
    }

    /**
     * Verifies {@code wrap} rejects a {@code null} payload and a {@code null} tenant.
     */
    @Test
    void wrapRejectsMissingPayloadOrTenant() {
        InvoiceIssued event = new InvoiceIssued(AGGREGATE_ID);
        TenantId tenant = TenantId.of(BUSINESS_ID);

        assertValidationFailure(() -> EventEnvelope.wrap(null, tenant, AGGREGATE_VERSION, OCCURRED_AT, null, null),
                String.format(MSG_REQUIRED, FIELD_PAYLOAD));
        assertValidationFailure(() -> EventEnvelope.wrap(event, null, AGGREGATE_VERSION, OCCURRED_AT, null, null),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }
}
