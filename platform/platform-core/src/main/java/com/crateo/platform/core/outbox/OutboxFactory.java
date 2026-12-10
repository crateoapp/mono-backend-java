package com.crateo.platform.core.outbox;

import com.crateo.platform.core.actor.CurrentActor;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds each module's {@code OutboxWriter} (producing modules) and {@code ProcessedEvents} (consuming modules) on
 * the module's own pool, so all of them share one JSON mapper, clock and actor source. Every module's
 * {@code <Module>PersistenceConfig} calls this.
 *
 * <p>{@code @Validated}: Spring checks every argument constraint before the method runs, so a bad argument fails
 * before {@code new JdbcTemplate(null)} could throw Spring's own {@code IllegalArgumentException}. This needs a
 * proxyable class, so it stays a plain non-final class.
 */
@Component
@Validated
public class OutboxFactory {

    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final ObjectProvider<CurrentActor> currentActor;

    /**
     * Creates the factory.
     *
     * @param jsonMapper   serialises event envelopes
     * @param clock        gives event and marker times
     * @param currentActor gives {@code actorUserId}, when a {@code CurrentActor} bean exists
     */
    public OutboxFactory(JsonMapper jsonMapper, Clock clock, ObjectProvider<CurrentActor> currentActor) {
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.currentActor = currentActor;
    }

    /**
     * Creates the outbox writer for {@code module}, writing to {@code outbox_event} through {@code dataSource}.
     *
     * @param module     the producing module, e.g. {@code order}
     * @param dataSource the module's pool
     * @return the writer
     * @throws ConstraintViolationException when {@code module} is blank or {@code dataSource} is null
     */
    public OutboxWriter outboxWriter(@NotBlank String module, @NotNull DataSource dataSource) {
        return new OutboxWriter(module, dataSource, new OutboxEventRepository(new JdbcTemplate(dataSource)),
                jsonMapper, clock, currentActor);
    }

    /**
     * Creates the record of processed events for {@code module}, writing to {@code processed_event} through
     * {@code dataSource}.
     *
     * @param module     the consuming module, e.g. {@code notification}
     * @param dataSource the module's pool
     * @return the record of processed events
     * @throws ConstraintViolationException when {@code module} is blank or {@code dataSource} is null
     */
    public ProcessedEvents processedEvents(@NotBlank String module, @NotNull DataSource dataSource) {
        return new ProcessedEvents(module, dataSource, new ProcessedEventRepository(new JdbcTemplate(dataSource)),
                clock);
    }
}
