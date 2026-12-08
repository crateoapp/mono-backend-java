package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.BLANK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.CLOCK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.KEY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.MODULE;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.request;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.IssueStock;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.Issued;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code IdempotencyFactory}: what it builds is tied to the given module and pool, and every argument is checked
 * before anything is built.
 */
class IdempotencyFactoryTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final IdempotencyFactory factory =
            new IdempotencyFactory(jsonMapper, new RequestHasher(jsonMapper), CLOCK);

    /**
     * Verifies the command idempotency belongs to the given module and pool: outside that pool's transaction it
     * refuses to run, naming the module.
     */
    @Test
    void commandIdempotencyIsBoundToModule() {
        CommandIdempotency idempotency = factory.commandIdempotency(MODULE, mock(DataSource.class));
        IssueStock command = request();

        assertThatThrownBy(() -> idempotency.call(OPERATION, KEY, command, Issued.class,
                IdempotencyTestFixtures::result))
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
        JsonMapper mapper = JsonMapper.builder().build();
        IdempotencyFactory target = new IdempotencyFactory(mapper, new RequestHasher(mapper), CLOCK);
        DataSource pool = mock(DataSource.class);
        return Stream.of(
                () -> target.commandIdempotency(BLANK, pool),
                () -> target.commandIdempotency(MODULE, null));
    }

    /**
     * Returns constructor calls that each pass one {@code null} argument.
     *
     * @return the calls
     */
    static Stream<ThrowingCallable> invalidConstructions() {
        JsonMapper mapper = JsonMapper.builder().build();
        RequestHasher hasher = new RequestHasher(mapper);
        return Stream.of(
                () -> new IdempotencyFactory(null, hasher, CLOCK),
                () -> new IdempotencyFactory(mapper, null, CLOCK),
                () -> new IdempotencyFactory(mapper, hasher, null));
    }
}
