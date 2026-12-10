package com.crateo.platform.core.idempotency;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds each command-taking module's {@code CommandIdempotency} on the module's own pool, so all of them share one
 * JSON mapper, request hasher and clock. The {@code <Module>PersistenceConfig} of every such module calls this.
 *
 * <p>{@code @Validated}: Spring checks every argument constraint before the method runs. This needs a proxyable
 * class, so it stays a plain non-final class.
 */
@Component
@Validated
public class IdempotencyFactory {

    private final JsonMapper jsonMapper;
    private final RequestHasher requestHasher;
    private final Clock clock;

    /**
     * Creates the factory.
     *
     * @param jsonMapper    stores and reads back results
     * @param requestHasher fingerprints requests
     * @param clock         gives record times
     */
    public IdempotencyFactory(JsonMapper jsonMapper, RequestHasher requestHasher, Clock clock) {
        this.jsonMapper = jsonMapper;
        this.requestHasher = requestHasher;
        this.clock = clock;
    }

    /**
     * Creates the command idempotency of {@code module}, writing to {@code idempotency_record} through
     * {@code dataSource}.
     *
     * @param module     the module, e.g. {@code inventory}
     * @param dataSource the module's pool
     * @return the command idempotency
     * @throws ConstraintViolationException when {@code module} is blank or {@code dataSource} is null
     */
    public CommandIdempotency commandIdempotency(@NotBlank String module, @NotNull DataSource dataSource) {
        return new CommandIdempotency(module, dataSource, new IdempotencyRecordRepository(new JdbcTemplate(dataSource)),
                jsonMapper, requestHasher, clock);
    }
}
