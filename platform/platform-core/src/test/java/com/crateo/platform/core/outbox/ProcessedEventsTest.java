package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_PROCESSED_EVENT_SQL;
import static com.crateo.platform.core.outbox.OutboxConstants.MAX_CONSUMER_LENGTH;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.CLOCK;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.CONSUMER;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.MODULE;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static com.crateo.platform.core.testsupport.TestSupport.inTransactionOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import com.crateo.platform.core.persistence.UuidBytes;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/**
 * Tests {@code ProcessedEvents} without a database: the marker row, a duplicate turning into {@code false}, other
 * database errors propagating, the transaction check, and argument validation.
 */
class ProcessedEventsTest {

    private static final int EVENT_ID_ARG = 0;
    private static final int CONSUMER_ARG = 1;
    private static final int PROCESSED_AT_ARG = 2;
    private static final String BLANK = "   ";
    private static final String DUPLICATE = "Duplicate entry for key 'PRIMARY'";
    private static final String OTHER_FAILURE = "Column 'consumer' cannot be null";

    private final DataSource dataSource = mock(DataSource.class);
    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final ProcessedEvents processedEvents =
            new ProcessedEvents(MODULE, dataSource, new ProcessedEventRepository(jdbc), CLOCK);

    /**
     * Verifies the first marker is inserted with the event ID, the consumer and the clock's instant in UTC, and
     * {@code markProcessed} returns {@code true}.
     */
    @Test
    void firstMarkerIsInserted() {
        UUID eventId = Ids.newId();

        boolean first = inTransactionOf(dataSource, () -> processedEvents.markProcessed(CONSUMER, eventId));

        assertThat(first).isTrue();
        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(INSERT_PROCESSED_EVENT_SQL);
        assertThat((byte[]) update.args().get(EVENT_ID_ARG)).containsExactly(UuidBytes.toBytes(eventId));
        assertThat(update.args().get(CONSUMER_ARG)).isEqualTo(CONSUMER);
        assertThat(update.args().get(PROCESSED_AT_ARG)).isEqualTo(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies a primary-key clash means the event was already processed: {@code markProcessed} returns
     * {@code false} instead of throwing.
     */
    @Test
    void duplicateReturnsFalse() {
        jdbc.failWith(new DuplicateKeyException(DUPLICATE));

        assertThat(inTransactionOf(dataSource, () -> processedEvents.markProcessed(CONSUMER, Ids.newId()))).isFalse();
    }

    /**
     * Verifies any other database error propagates unchanged.
     */
    @Test
    void otherDatabaseErrorPropagates() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException(OTHER_FAILURE);
        jdbc.failWith(failure);

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> processedEvents.markProcessed(CONSUMER,
                Ids.newId())))
                .isSameAs(failure);
    }

    /**
     * Verifies a marker outside a transaction of the module is refused, naming the module, and nothing is inserted.
     */
    @Test
    void refusesMarkerWithoutTransaction() {
        UUID eventId = Ids.newId();

        assertThatThrownBy(() -> processedEvents.markProcessed(CONSUMER, eventId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
        assertThat(jdbc.updates()).isEmpty();
    }

    /**
     * Verifies a blank or too-long consumer, or a {@code null} event ID, is rejected.
     *
     * @param call the call with one bad argument
     */
    @ParameterizedTest
    @MethodSource("invalidMarkers")
    void rejectsInvalidArgument(ThrowingCallable call) {
        expectValidationFailure(call);
    }

    /**
     * Verifies each constructor argument is required.
     *
     * @param construction the constructor call with one bad argument
     */
    @ParameterizedTest
    @MethodSource("invalidConstructions")
    void constructorRejectsMissingArgument(ThrowingCallable construction) {
        expectValidationFailure(construction);
    }

    /**
     * Returns calls that each pass one bad argument to {@code markProcessed}.
     *
     * @return the calls
     */
    static Stream<ThrowingCallable> invalidMarkers() {
        DataSource dataSource = mock(DataSource.class);
        ProcessedEvents processedEvents = new ProcessedEvents(MODULE, dataSource,
                new ProcessedEventRepository(new RecordingJdbcTemplate()), CLOCK);
        String tooLong = StringUtils.repeat('x', MAX_CONSUMER_LENGTH + 1);
        return Stream.of(
                () -> processedEvents.markProcessed(BLANK, Ids.newId()),
                () -> processedEvents.markProcessed(tooLong, Ids.newId()),
                () -> processedEvents.markProcessed(CONSUMER, null));
    }

    /**
     * Returns constructor calls that each pass one blank or {@code null} argument.
     *
     * @return the calls
     */
    static Stream<ThrowingCallable> invalidConstructions() {
        DataSource dataSource = mock(DataSource.class);
        ProcessedEventRepository repository = new ProcessedEventRepository(new RecordingJdbcTemplate());
        return Stream.of(
                () -> new ProcessedEvents(BLANK, dataSource, repository, CLOCK),
                () -> new ProcessedEvents(MODULE, null, repository, CLOCK),
                () -> new ProcessedEvents(MODULE, dataSource, null, CLOCK),
                () -> new ProcessedEvents(MODULE, dataSource, repository, null));
    }
}
