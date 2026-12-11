package com.crateo.platform.core.idempotency;

import static com.crateo.platform.contracts.Constants.SYSTEM_TENANT_ID;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.INSERT_IDEMPOTENCY_RECORD_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.UPDATE_IDEMPOTENCY_RESPONSE_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.CLOCK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.KEY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.MODULE;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.request;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.result;
import static com.crateo.platform.core.persistence.PersistenceConstants.MSG_NO_MODULE_TRANSACTION;
import static com.crateo.platform.core.testsupport.TestSupport.inTransactionOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.IssueStock;
import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.Issued;
import com.crateo.platform.core.persistence.UuidBytes;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code CommandIdempotency} without a database: the first call's claim and stored response, the tenant its
 * record is keyed under (the business, or {@code TenantId.system()} in the system scope), and the transaction and
 * scope checks. Argument constraints run only through the Spring proxy, so
 * {@code IdempotencyFactoryContextTest} covers them. Repeats, reused keys and concurrency need a real table and are
 * covered by {@code IdempotencyIntegrationTest}.
 */
class CommandIdempotencyTest {

    private static final String JSON_NULL = "null";
    private static final int RESPONSE_ARG = 0;
    private static final int BUSINESS_ID_ARG = 0;
    private static final int CLAIM = 0;
    private static final int STORE = 1;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final DataSource dataSource = mock(DataSource.class);
    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final CommandIdempotency commandIdempotency = new CommandIdempotency(MODULE, dataSource,
            new IdempotencyRecordRepository(jdbc), jsonMapper, new RequestHasher(jsonMapper), CLOCK);
    private final TenantId tenant = TenantId.of(Ids.newId());
    private final AtomicInteger runs = new AtomicInteger();

    /**
     * Verifies the first {@code call} claims the record, runs the work once, stores its result as JSON and returns it.
     */
    @Test
    void firstCallRunsWorkAndStoresResult() {
        Issued returned = inModuleTransaction(() -> commandIdempotency.call(OPERATION, KEY, request(), Issued.class,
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
            commandIdempotency.run(OPERATION, KEY, request(), runs::incrementAndGet);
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

        assertThatThrownBy(() -> TenantContext.callAs(tenant, () -> commandIdempotency.call(OPERATION, KEY, command,
                Issued.class, this::countedResult)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_MODULE_TRANSACTION, MODULE));
        assertNothingHappened();
    }

    /**
     * Verifies a call with no scope at all, neither a tenant nor the system scope, is refused before anything is
     * written or run.
     */
    @Test
    void refusesCallWithoutTenant() {
        IssueStock command = request();

        assertThatThrownBy(() -> inTransactionOf(dataSource, () -> commandIdempotency.call(OPERATION, KEY, command,
                Issued.class, this::countedResult)))
                .isInstanceOf(IllegalStateException.class);
        assertNothingHappened();
    }

    /**
     * Verifies a call in the system scope, for a command that belongs to no business, runs the work once and keys its
     * record under {@code TenantId.system()}, so it can never collide with a business's record.
     */
    @Test
    void callAsSystemKeysRecordUnderSystemTenant() {
        Issued returned = inTransactionOf(dataSource, () -> TenantContext.callAsSystem(() ->
                commandIdempotency.call(OPERATION, KEY, request(), Issued.class, this::countedResult)));

        assertThat(returned).isEqualTo(result());
        assertThat(runs).hasValue(1);
        assertThat((byte[]) jdbc.updates().get(CLAIM).args().get(BUSINESS_ID_ARG))
                .isEqualTo(UuidBytes.toBytes(SYSTEM_TENANT_ID));
    }

    /**
     * Verifies a call as a business keys its record under that business.
     */
    @Test
    void callAsTenantKeysRecordUnderTenant() {
        inModuleTransaction(() -> commandIdempotency.call(OPERATION, KEY, request(), Issued.class,
                this::countedResult));

        assertThat((byte[]) jdbc.updates().get(CLAIM).args().get(BUSINESS_ID_ARG))
                .isEqualTo(UuidBytes.toBytes(tenant.value()));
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
