package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.outbox.OutboxConstants.MAX_CONSUMER_LENGTH;

import com.crateo.platform.core.persistence.ModuleTransactions;
import com.crateo.platform.core.retention.AbstractRetainedRecords;
import com.crateo.platform.core.retention.RetainedTable;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.UUID;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;

/**
 * Records which events a consumer has handled, in the consuming module's {@code processed_event} table, so a
 * redelivered event (Kafka delivers at least once) causes no second side effect. One instance per consuming module,
 * built by {@code OutboxFactory}; the SQL lives in {@code ProcessedEventRepository}.
 *
 * <p>Call {@code markProcessed} first, inside the same transaction as the side effect, and skip the work when it
 * returns {@code false}. If the transaction rolls back, the marker goes too and the redelivery is handled normally.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 */
@Validated
public class ProcessedEvents extends AbstractRetainedRecords {

    private static final Logger log = LoggerFactory.getLogger(ProcessedEvents.class);

    private final ProcessedEventRepository processedEventRepository;
    private final Clock clock;

    /**
     * Creates the record of processed events for {@code module}; only {@code OutboxFactory} calls this.
     *
     * @param module                   the module, e.g. {@code notification}
     * @param dataSource               the module's pool, whose transaction every marker must join
     * @param processedEventRepository writes {@code processed_event} on {@code dataSource}
     * @param clock                    gives {@code processed_at}
     */
    ProcessedEvents(String module, DataSource dataSource, ProcessedEventRepository processedEventRepository,
                    Clock clock) {
        super(module, dataSource, RetainedTable.PROCESSED_EVENT);
        this.processedEventRepository = processedEventRepository;
        this.clock = clock;
    }

    /**
     * Marks {@code eventId} as processed by {@code consumer}: checks that a transaction of this module is active, then
     * inserts the marker. Returns {@code false} when the marker already exists, i.e. the event
     * is a duplicate and the caller must skip it. If another transaction is inserting the same marker at the same
     * time, this waits for it and then returns {@code false}, so only one of them runs the side effect.
     *
     * @param consumer the consumer's stable name, e.g. {@code notification.invoice-issued}
     * @param eventId  the event's {@code eventId}
     * @return {@code true} the first time, {@code false} for a duplicate
     * @throws ConstraintViolationException when {@code consumer} is blank or longer than its column, or
     *                                      {@code eventId} is null
     * @throws IllegalStateException        when no transaction of this module is active
     */
    public boolean markProcessed(@NotBlank @Size(max = MAX_CONSUMER_LENGTH) String consumer, @NotNull UUID eventId) {
        ModuleTransactions.requireActive(module(), dataSource());
        boolean inserted = processedEventRepository.insert(eventId, consumer, clock.instant());
        if (!inserted) {
            log.debug("Skipping event {} already processed by {} in {}", eventId, consumer, module());
        }
        return inserted;
    }
}
