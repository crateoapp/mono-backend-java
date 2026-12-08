package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxTestFixtures.CLOCK;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.CONSUMER;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.MODULE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.actorProvider;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.event;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.actor.CurrentActor;
import com.crateo.platform.core.outbox.OutboxTestFixtures.StockCounted;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code OutboxFactory}: what it builds is tied to the given module and pool, and every argument is checked
 * before anything is built.
 */
class OutboxFactoryTest {

    private static final String BLANK = "   ";
    private static final long AGGREGATE_VERSION = 0L;

    private final DataSource dataSource = mock(DataSource.class);
    private final OutboxFactory factory = new OutboxFactory(JsonMapper.builder().build(), CLOCK, actorProvider(null));

    /**
     * Verifies the writer belongs to the given module and pool: outside that pool's transaction it refuses to write,
     * naming the module.
     */
    @Test
    void outboxWriterIsBoundToModule() {
        OutboxWriter writer = factory.outboxWriter(MODULE, dataSource);
        StockCounted event = event();

        assertThatThrownBy(() -> writer.write(event, AGGREGATE_VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }

    /**
     * Verifies the record of processed events belongs to the given module and pool, the same way.
     */
    @Test
    void processedEventsIsBoundToModule() {
        ProcessedEvents processedEvents = factory.processedEvents(MODULE, dataSource);
        UUID eventId = Ids.newId();

        assertThatThrownBy(() -> processedEvents.markProcessed(CONSUMER, eventId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }

    /**
     * Verifies a blank module or {@code null} pool is rejected with {@code COMMON_VALIDATION_FAILED}, not Spring's
     * {@code IllegalArgumentException} from {@code JdbcTemplate}.
     *
     * @param call the factory call with one bad argument
     */
    @ParameterizedTest
    @MethodSource("invalidBuilds")
    void rejectsInvalidArgument(ThrowingCallable call) {
        expectValidationFailure(call);
    }

    /**
     * Verifies each constructor argument is required.
     *
     * @param construction the constructor call with one {@code null} argument
     */
    @ParameterizedTest
    @MethodSource("invalidConstructions")
    void constructorRejectsMissingArgument(ThrowingCallable construction) {
        expectValidationFailure(construction);
    }

    /**
     * Returns factory calls that each pass one bad argument.
     *
     * @return the calls
     */
    static Stream<ThrowingCallable> invalidBuilds() {
        DataSource dataSource = mock(DataSource.class);
        OutboxFactory factory = new OutboxFactory(JsonMapper.builder().build(), CLOCK, actorProvider(null));
        return Stream.of(
                () -> factory.outboxWriter(BLANK, dataSource),
                () -> factory.outboxWriter(MODULE, null),
                () -> factory.processedEvents(BLANK, dataSource),
                () -> factory.processedEvents(MODULE, null));
    }

    /**
     * Returns constructor calls that each pass one {@code null} argument.
     *
     * @return the calls
     */
    static Stream<ThrowingCallable> invalidConstructions() {
        JsonMapper jsonMapper = JsonMapper.builder().build();
        ObjectProvider<CurrentActor> actor = actorProvider(null);
        return Stream.of(
                () -> new OutboxFactory(null, CLOCK, actor),
                () -> new OutboxFactory(jsonMapper, null, actor),
                () -> new OutboxFactory(jsonMapper, CLOCK, null));
    }
}
