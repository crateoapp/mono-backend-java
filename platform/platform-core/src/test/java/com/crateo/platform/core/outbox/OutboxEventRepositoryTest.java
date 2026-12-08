package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_OUTBOX_EVENT_SQL;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.AGGREGATE_ID;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.AGGREGATE_TYPE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.EVENT_TYPE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.NOW;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.TOPIC;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.event;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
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
import org.junit.jupiter.api.Test;

/**
 * Tests {@code OutboxEventRepository} without a database: the statement and its arguments, in column order, and the
 * constructor check.
 */
class OutboxEventRepositoryTest {

    private static final String PAYLOAD_JSON = "{\"eventType\":\"StockCounted\"}";
    private static final long AGGREGATE_VERSION = 0L;
    private static final int EVENT_ID_ARG = 0;
    private static final int BUSINESS_ID_ARG = 1;
    private static final int FIRST_TEXT_ARG = 2;
    private static final int ARG_COUNT = 8;

    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final OutboxEventRepository repository = new OutboxEventRepository(jdbc);

    /**
     * Verifies the row is inserted with the IDs as {@code BINARY(16)} bytes, the routing columns, the given payload
     * and {@code occurredAt} as a UTC wall-clock time.
     */
    @Test
    void insertsRowInColumnOrder() {
        TenantId tenant = TenantId.of(Ids.newId());
        EventEnvelope<StockCounted> envelope = EventEnvelope.wrap(event(), tenant, AGGREGATE_VERSION, NOW, null, null);

        repository.insert(TOPIC, envelope, PAYLOAD_JSON);

        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(INSERT_OUTBOX_EVENT_SQL);
        assertThat(update.args()).hasSize(ARG_COUNT);
        assertThat((byte[]) update.args().get(EVENT_ID_ARG)).containsExactly(UuidBytes.toBytes(envelope.eventId()));
        assertThat((byte[]) update.args().get(BUSINESS_ID_ARG)).containsExactly(UuidBytes.toBytes(tenant.value()));
        assertThat(update.args().subList(FIRST_TEXT_ARG, ARG_COUNT)).containsExactly(AGGREGATE_TYPE, AGGREGATE_ID,
                EVENT_TYPE, TOPIC, PAYLOAD_JSON, LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies the template is required.
     */
    @Test
    void constructorRejectsNullTemplate() {
        expectValidationFailure(() -> new OutboxEventRepository(null));
    }
}
