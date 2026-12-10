package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxTestFixtures.CLOCK;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.CONSUMER;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.MODULE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.actorProvider;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.event;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.outbox.OutboxTestFixtures.StockCounted;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code OutboxFactory}: what it builds is tied to the given module and pool. Argument constraints run only
 * through the Spring proxy, so {@code OutboxFactoryContextTest} covers them.
 */
class OutboxFactoryTest {

    private static final long AGGREGATE_VERSION = 0L;

    private final DataSource dataSource = mock(DataSource.class);
    private final OutboxFactory outboxFactory =
            new OutboxFactory(JsonMapper.builder().build(), CLOCK, actorProvider(null));

    /**
     * Verifies the writer belongs to the given module and pool: outside that pool's transaction it refuses to write,
     * naming the module.
     */
    @Test
    void outboxWriterIsBoundToModule() {
        OutboxWriter outboxWriter = outboxFactory.outboxWriter(MODULE, dataSource);
        StockCounted event = event();

        assertThatThrownBy(() -> outboxWriter.write(event, AGGREGATE_VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }

    /**
     * Verifies the record of processed events belongs to the given module and pool, the same way.
     */
    @Test
    void processedEventsIsBoundToModule() {
        ProcessedEvents processedEvents = outboxFactory.processedEvents(MODULE, dataSource);
        UUID eventId = Ids.newId();

        assertThatThrownBy(() -> processedEvents.markProcessed(CONSUMER, eventId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }
}
