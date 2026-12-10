package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.CLOCK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.KEY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.MODULE;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.request;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.IssueStock;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.Issued;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code IdempotencyFactory}: what it builds is tied to the given module and pool. Argument constraints run
 * only through the Spring proxy, so {@code IdempotencyFactoryContextTest} covers them.
 */
class IdempotencyFactoryTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final IdempotencyFactory idempotencyFactory =
            new IdempotencyFactory(jsonMapper, new RequestHasher(jsonMapper), CLOCK);

    /**
     * Verifies the command idempotency belongs to the given module and pool: outside that pool's transaction it
     * refuses to run, naming the module.
     */
    @Test
    void commandIdempotencyIsBoundToModule() {
        CommandIdempotency commandIdempotency = idempotencyFactory.commandIdempotency(MODULE, mock(DataSource.class));
        IssueStock command = request();

        assertThatThrownBy(() -> commandIdempotency.call(OPERATION, KEY, command, Issued.class,
                IdempotencyTestFixtures::result))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
    }
}
