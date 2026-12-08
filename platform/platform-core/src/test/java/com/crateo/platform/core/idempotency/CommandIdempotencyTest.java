package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.INSERT_IDEMPOTENCY_RECORD_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MAX_OPERATION_LENGTH;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.UPDATE_IDEMPOTENCY_RESPONSE_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.BLANK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.CLOCK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.KEY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.MODULE;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.request;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.result;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static com.crateo.platform.core.testsupport.TestSupport.inTransactionOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.IssueStock;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.Issued;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code CommandIdempotency} without a database: the first call's claim and stored response, the transaction
 * and tenant checks, and argument validation. Repeats, reused keys and concurrency need a real table and are covered
 * by {@code IdempotencyIntegrationTest}.
 */
class CommandIdempotencyTest {

    private static final String JSON_NULL = "null";
    private static final int RESPONSE_ARG = 0;
    private static final int CLAIM = 0;
    private static final int STORE = 1;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final DataSource dataSource = mock(DataSource.class);
    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final CommandIdempotency idempotency = new CommandIdempotency(MODULE, dataSource,
            new IdempotencyRecordRepository(jdbc), jsonMapper, new RequestHasher(jsonMapper), CLOCK);
    private final TenantId tenant = TenantId.of(Ids.newId());
    private final AtomicInteger runs = new AtomicInteger();

    /**
     * Verifies the first {@code call} claims the record, runs the work once, stores its result as JSON and returns it.
     */
    @Test
    void firstCallRunsWorkAndStoresResult() {
        Issued returned = inModuleTransaction(() -> idempotency.call(OPERATION, KEY, request(), Issued.class,
                this::countedResult));

        assertThat(returned).isEqualTo(result());
        assertThat(runs).hasValue(1);
        List<Update> updates = jdbc.updates();
        assertThat(updates).extracting(Update::sql)
                .containsExactly(INSERT_IDEMPOTENCY_RECORD_SQL, UPDATE_IDEMPOTENCY_RESPONSE_SQL);
        assertThat(updates.get(STORE).args().get(RESPONSE_ARG)).isEqualTo(jsonMapper.writeValueAsString(result()));
    }

    /**
     * Verifies the first {@code run} runs the work once and stores JSON {@code null}.
     */
    @Test
    void firstRunRunsWorkAndStoresJsonNull() {
        inModuleTransaction(() -> {
            idempotency.run(OPERATION, KEY, request(), runs::incrementAndGet);
            return runs.get();
        });

        assertThat(runs).hasValue(1);
        assertThat(jdbc.updates().get(CLAIM).sql()).isEqualTo(INSERT_IDEMPOTENCY_RECORD_SQL);
        assertThat(jdbc.updates().get(STORE).args().get(RESPONSE_ARG)).isEqualTo(JSON_NULL);
    }

    /**
     * Verifies a call outside a transaction of this module is refused, naming the module, before anything is
     * written or run.
     */
    @Test
    void refusesCallWithoutTransaction() {
        IssueStock command = request();

        assertThatThrownBy(() -> TenantContext.callAs(tenant, () -> idempotency.call(OPERATION, KEY, command,
                Issued.class, this::countedResult)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
        assertNothingHappened();
    }

    /**
     * Verifies a call with no tenant is refused before anything is written or run.
     */
    @Test
    void refusesCallWithoutTenant() {
        IssueStock command = request();

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> idempotency.call(OPERATION, KEY, command,
                Issued.class, this::countedResult)))
                .isInstanceOf(IllegalStateException.class);
        assertNothingHappened();
    }

    /**
     * Verifies a call in a system scope is refused: every record belongs to one business.
     */
    @Test
    void refusesCallAsSystem() {
        IssueStock command = request();

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> TenantContext.callAsSystem(() ->
                idempotency.call(OPERATION, KEY, command, Issued.class, this::countedResult))))
                .isInstanceOf(IllegalStateException.class);
        assertNothingHappened();
    }

    /**
     * Verifies each bad argument to {@code call} or {@code run} is rejected before anything is written or run.
     *
     * @param invalidCall the call with one bad argument
     */
    @ParameterizedTest
    @MethodSource("invalidCalls")
    void rejectsInvalidArgument(ThrowingCallable invalidCall) {
        expectValidationFailure(invalidCall);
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
     * Returns {@code call} and {@code run} invocations that each pass one bad argument.
     *
     * @return the invocations
     */
    static Stream<ThrowingCallable> invalidCalls() {
        JsonMapper mapper = JsonMapper.builder().build();
        CommandIdempotency target = new CommandIdempotency(MODULE, mock(DataSource.class),
                new IdempotencyRecordRepository(new RecordingJdbcTemplate()), mapper, new RequestHasher(mapper), CLOCK);
        String tooLong = StringUtils.repeat('x', MAX_OPERATION_LENGTH + 1);
        IssueStock command = request();
        Runnable noWork = () -> { };
        return Stream.of(
                () -> target.call(BLANK, KEY, command, Issued.class, IdempotencyTestFixtures::result),
                () -> target.call(tooLong, KEY, command, Issued.class, IdempotencyTestFixtures::result),
                () -> target.call(OPERATION, null, command, Issued.class, IdempotencyTestFixtures::result),
                () -> target.call(OPERATION, KEY, null, Issued.class, IdempotencyTestFixtures::result),
                () -> target.call(OPERATION, KEY, command, null, IdempotencyTestFixtures::result),
                () -> target.call(OPERATION, KEY, command, Issued.class, null),
                () -> target.run(BLANK, KEY, command, noWork),
                () -> target.run(OPERATION, null, command, noWork),
                () -> target.run(OPERATION, KEY, null, noWork),
                () -> target.run(OPERATION, KEY, command, null));
    }

    /**
     * Returns constructor calls that each pass one blank or {@code null} argument.
     *
     * @return the calls
     */
    static Stream<ThrowingCallable> invalidConstructions() {
        JsonMapper mapper = JsonMapper.builder().build();
        DataSource pool = mock(DataSource.class);
        IdempotencyRecordRepository repository = new IdempotencyRecordRepository(new RecordingJdbcTemplate());
        RequestHasher hasher = new RequestHasher(mapper);
        return Stream.of(
                () -> new CommandIdempotency(BLANK, pool, repository, mapper, hasher, CLOCK),
                () -> new CommandIdempotency(MODULE, null, repository, mapper, hasher, CLOCK),
                () -> new CommandIdempotency(MODULE, pool, null, mapper, hasher, CLOCK),
                () -> new CommandIdempotency(MODULE, pool, repository, null, hasher, CLOCK),
                () -> new CommandIdempotency(MODULE, pool, repository, mapper, null, CLOCK),
                () -> new CommandIdempotency(MODULE, pool, repository, mapper, hasher, null));
    }

    /**
     * Runs {@code work} as this test's tenant inside a transaction of the module.
     *
     * @param work the work
     * @param <T>  the result type
     * @return what {@code work} returned
     */
    private <T> T inModuleTransaction(Supplier<T> work) {
        return inTransactionOf(dataSource, () -> TenantContext.callAs(tenant, work));
    }

    /**
     * Counts a run of the work and returns the sample result.
     *
     * @return the sample result
     */
    private Issued countedResult() {
        runs.incrementAndGet();
        return result();
    }

    /**
     * Asserts the work never ran and nothing was written.
     */
    private void assertNothingHappened() {
        assertThat(runs).hasValue(0);
        assertThat(jdbc.updates()).isEmpty();
    }
}
