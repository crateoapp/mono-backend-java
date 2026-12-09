package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_PROCESSED_EVENT_SQL;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.CONSUMER;
import static com.crateo.platform.core.outbox.OutboxTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.persistence.UuidBytes;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/**
 * Tests {@code ProcessedEventRepository} without a database: the statement and its arguments, a duplicate key
 * becoming {@code false}, and other errors propagating.
 */
class ProcessedEventRepositoryTest {

    private static final String DUPLICATE = "Duplicate entry for key 'PRIMARY'";
    private static final String OTHER_FAILURE = "Column 'consumer' cannot be null";
    private static final int EVENT_ID_ARG = 0;
    private static final int CONSUMER_ARG = 1;
    private static final int ARG_COUNT = 3;

    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final ProcessedEventRepository processedEventRepository = new ProcessedEventRepository(jdbc);

    /**
     * Verifies a new marker is inserted with the event ID as bytes, the consumer and the time in UTC.
     */
    @Test
    void insertsMarker() {
        UUID eventId = Ids.newId();

        assertThat(processedEventRepository.insert(eventId, CONSUMER, NOW)).isTrue();

        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(INSERT_PROCESSED_EVENT_SQL);
        assertThat(update.args()).hasSize(ARG_COUNT);
        assertThat((byte[]) update.args().get(EVENT_ID_ARG)).containsExactly(UuidBytes.toBytes(eventId));
        assertThat(update.args().subList(CONSUMER_ARG, ARG_COUNT))
                .containsExactly(CONSUMER, LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies a duplicate key means the marker exists: {@code false}, not an exception.
     */
    @Test
    void duplicateReturnsFalse() {
        jdbc.failWith(new DuplicateKeyException(DUPLICATE));

        assertThat(processedEventRepository.insert(Ids.newId(), CONSUMER, NOW)).isFalse();
    }

    /**
     * Verifies any other database error propagates unchanged.
     */
    @Test
    void otherErrorPropagates() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException(OTHER_FAILURE);
        jdbc.failWith(failure);
        UUID eventId = Ids.newId();

        assertThatThrownBy(() -> processedEventRepository.insert(eventId, CONSUMER, NOW)).isSameAs(failure);
    }
}
