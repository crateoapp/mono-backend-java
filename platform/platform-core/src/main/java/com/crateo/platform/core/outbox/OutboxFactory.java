package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.CoreConstants.FIELD_CLOCK;
import static com.crateo.platform.core.CoreConstants.FIELD_DATA_SOURCE;
import static com.crateo.platform.core.CoreConstants.FIELD_JSON_MAPPER;
import static com.crateo.platform.core.CoreConstants.FIELD_MODULE;
import static com.crateo.platform.core.outbox.OutboxConstants.FIELD_CURRENT_ACTOR;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.actor.CurrentActor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds each module's {@code OutboxWriter} (producing modules) and {@code ProcessedEvents} (consuming modules) on
 * the module's own pool, so all of them share one JSON mapper, clock and actor source. Every module's
 * {@code <Module>PersistenceConfig} calls this.
 *
 * <p>{@code @Validated}: Spring checks every argument constraint before the method runs. This needs a proxyable
 * class, so it stays a plain non-final class; the writer and record constructors repeat the checks with
 * {@code Guards}.
 */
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
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any argument is null
     */
    public OutboxFactory(@NotNull JsonMapper jsonMapper, @NotNull Clock clock,
                         @NotNull ObjectProvider<CurrentActor> currentActor) {
        Guards.requireNonNull(jsonMapper, FIELD_JSON_MAPPER);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        Guards.requireNonNull(currentActor, FIELD_CURRENT_ACTOR);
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
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank or
     *                         {@code dataSource} is null
     */
    public OutboxWriter outboxWriter(@NotBlank String module, @NotNull DataSource dataSource) {
        requireModuleAndDataSource(module, dataSource);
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
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank or
     *                         {@code dataSource} is null
     */
    public ProcessedEvents processedEvents(@NotBlank String module, @NotNull DataSource dataSource) {
        requireModuleAndDataSource(module, dataSource);
        return new ProcessedEvents(module, dataSource, new ProcessedEventRepository(new JdbcTemplate(dataSource)),
                clock);
    }

    /**
     * Checks the arguments before anything is built: {@code new JdbcTemplate(null)} would otherwise fail first with
     * Spring's own {@code IllegalArgumentException}.
     *
     * @param module     the module
     * @param dataSource the module's pool
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank or
     *                         {@code dataSource} is null
     */
    private static void requireModuleAndDataSource(String module, DataSource dataSource) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNonNull(dataSource, FIELD_DATA_SOURCE);
    }
}
