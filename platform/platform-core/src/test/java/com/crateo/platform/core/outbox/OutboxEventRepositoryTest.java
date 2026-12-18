package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_OUTBOX_EVENT_SQL;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.AGGREGATE_ID;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.AGGREGATE_TYPE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.EVENT_TYPE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.NOW;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.TOPIC;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.event;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.event.EventEnvelope;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.outbox.OutboxTestFixtures.StockCounted;
import com.crateo.platform.core.persistence.UuidBytes;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code OutboxEventRepository} without a database: the statement and its arguments, in column order.
 */
class OutboxEventRepositoryTest {

    private static final String PAYLOAD_JSON = "{\"eventType\":\"StockCounted\"}";
    private static final long AGGREGATE_VERSION = 0L;
    private static final int EVENT_ID_ARG = 0;
    private static final int BUSINESS_ID_ARG = 1;
    private static final int FIRST_TEXT_ARG = 2;
    private static final int ARG_COUNT = 8;

    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final OutboxEventRepository outboxEventRepository = new OutboxEventRepository(jdbc);

    /**
     * Verifies the row is inserted with the IDs as {@code BINARY(16)} bytes, the routing columns, the given payload
     * and {@code occurredAt} as a UTC wall-clock time.
     */
    @Test
    void insertsRowInColumnOrder() {
        TenantId tenant = TenantId.of(Ids.newId());
        EventEnvelope<StockCounted> envelope = EventEnvelope.wrap(event(), tenant, AGGREGATE_VERSION, NOW, null, null);

        outboxEventRepository.insert(TOPIC, envelope, PAYLOAD_JSON);

        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(INSERT_OUTBOX_EVENT_SQL);
        assertThat(update.args()).hasSize(ARG_COUNT);
        assertThat((byte[]) update.args().get(EVENT_ID_ARG)).containsExactly(UuidBytes.toBytes(envelope.eventId()));
        assertThat((byte[]) update.args().get(BUSINESS_ID_ARG)).containsExactly(UuidBytes.toBytes(tenant.value()));
        assertThat(update.args().subList(FIRST_TEXT_ARG, ARG_COUNT)).containsExactly(AGGREGATE_TYPE, AGGREGATE_ID,
                EVENT_TYPE, TOPIC, PAYLOAD_JSON, LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies {@code insertAll} inserts every row with the same statement and column order as {@code insert}, in
     * the order given.
     */
    @Test
    void insertsAllRowsInColumnOrder() {
        TenantId tenant = TenantId.of(Ids.newId());
        EventEnvelope<StockCounted> first = EventEnvelope.wrap(event(), tenant, AGGREGATE_VERSION, NOW, null, null);
        EventEnvelope<StockCounted> second = EventEnvelope.wrap(event(), tenant, AGGREGATE_VERSION, NOW, null, null);

        outboxEventRepository.insertAll(List.of(new OutboxRow(TOPIC, first, PAYLOAD_JSON),
                new OutboxRow(TOPIC, second, PAYLOAD_JSON)));

        List<Update> updates = jdbc.updates();
        assertThat(updates).hasSize(2).allSatisfy(update -> {
            assertThat(update.sql()).isEqualTo(INSERT_OUTBOX_EVENT_SQL);
            assertThat(update.args()).hasSize(ARG_COUNT);
        });
        assertThat((byte[]) updates.getFirst().args().get(EVENT_ID_ARG))
                .containsExactly(UuidBytes.toBytes(first.eventId()));
        assertThat((byte[]) updates.getLast().args().get(EVENT_ID_ARG))
                .containsExactly(UuidBytes.toBytes(second.eventId()));
    }
}
