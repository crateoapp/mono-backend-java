package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.CoreConstants.FIELD_JDBC;
import static com.crateo.platform.core.outbox.OutboxConstants.INSERT_PROCESSED_EVENT_SQL;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.persistence.UuidBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Plain JDBC access to a module's {@code processed_event} table. JDBC rather than JPA because a duplicate insert must
 * leave the transaction usable: MySQL rolls back only the failed statement, whereas Hibernate would mark the whole
 * transaction rollback-only. Built with {@code new} by {@code OutboxFactory}, so its constraints are documentation and
 * the {@code Guards} checks enforce them.
 *
 * <p>A class, not a record: it is a service, and a record would expose its {@code JdbcTemplate} through an accessor
 * and give it meaningless {@code equals} and {@code toString}.
 */
@SuppressWarnings("ClassCanBeRecord")
final class ProcessedEventRepository {

    private final JdbcTemplate jdbc;

    /**
     * Creates the repository on the module's pool.
     *
     * @param jdbc runs the statement on the module's pool
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code jdbc} is null
     */
    ProcessedEventRepository(@NotNull JdbcTemplate jdbc) {
        Guards.requireNonNull(jdbc, FIELD_JDBC);
        this.jdbc = jdbc;
    }

    /**
     * Inserts the marker, turning the primary-key clash of a duplicate into {@code false}. If another transaction is
     * inserting the same marker, MySQL makes this insert wait for it first.
     *
     * @param eventId     the event's ID
     * @param consumer    the consumer's name
     * @param processedAt when the event was processed, stored as a UTC wall-clock time
     * @return {@code true} when inserted, {@code false} when the marker already existed
     */
    boolean insert(@NotNull UUID eventId, @NotBlank String consumer, @NotNull Instant processedAt) {
        try {
            jdbc.update(INSERT_PROCESSED_EVENT_SQL, UuidBytes.toBytes(eventId), consumer,
                    LocalDateTime.ofInstant(processedAt, ZoneOffset.UTC));
            return true;
        } catch (DuplicateKeyException duplicate) {
            return false;
        }
    }
}
