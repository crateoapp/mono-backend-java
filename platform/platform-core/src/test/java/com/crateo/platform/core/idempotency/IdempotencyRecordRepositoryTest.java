package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.INSERT_IDEMPOTENCY_RECORD_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.UPDATE_IDEMPOTENCY_RESPONSE_SQL;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.KEY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.NOW;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.OPERATION;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.persistence.UuidBytes;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate;
import com.crateo.platform.core.testsupport.RecordingJdbcTemplate.Update;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/**
 * Tests {@code IdempotencyRecordRepository}'s writes without a database: the claim and response statements and their
 * arguments, a duplicate claim becoming {@code false}, other errors propagating, and the constructor check. Reading a
 * record back is covered against MySQL by {@code IdempotencyIntegrationTest}.
 */
class IdempotencyRecordRepositoryTest {

    private static final byte[] REQUEST_HASH = {1, 2, 3};
    private static final String RESPONSE_JSON = "{\"quantity\":12}";
    private static final String DUPLICATE = "Duplicate entry for key 'PRIMARY'";
    private static final String OTHER_FAILURE = "Column 'request_hash' cannot be null";
    private static final int BUSINESS_ID_ARG = 0;
    private static final int OPERATION_ARG = 1;
    private static final int KEY_ARG = 2;
    private static final int REQUEST_HASH_ARG = 3;
    private static final int CREATED_AT_ARG = 4;
    private static final int RESPONSE_ARG = 0;
    private static final int RESPONSE_BUSINESS_ID_ARG = 1;
    private static final int RESPONSE_OPERATION_ARG = 2;
    private static final int RESPONSE_KEY_ARG = 3;

    private final RecordingJdbcTemplate jdbc = new RecordingJdbcTemplate();
    private final IdempotencyRecordRepository repository = new IdempotencyRecordRepository(jdbc);
    private final TenantId tenant = TenantId.of(Ids.newId());
    private final RecordId id = new RecordId(tenant, OPERATION, KEY);

    /**
     * Verifies a claim inserts the key columns, the hash and the time in UTC, and returns {@code true}.
     */
    @Test
    void claimInsertsRecord() {
        assertThat(repository.claim(id, REQUEST_HASH, NOW)).isTrue();

        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(INSERT_IDEMPOTENCY_RECORD_SQL);
        assertThat((byte[]) update.args().get(BUSINESS_ID_ARG)).containsExactly(UuidBytes.toBytes(tenant.value()));
        assertThat(update.args().get(OPERATION_ARG)).isEqualTo(OPERATION);
        assertThat(update.args().get(KEY_ARG)).isEqualTo(KEY.value());
        assertThat((byte[]) update.args().get(REQUEST_HASH_ARG)).containsExactly(REQUEST_HASH);
        assertThat(update.args().get(CREATED_AT_ARG)).isEqualTo(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies a duplicate key means the key was used before: {@code false}, not an exception.
     */
    @Test
    void duplicateClaimReturnsFalse() {
        jdbc.failWith(new DuplicateKeyException(DUPLICATE));

        assertThat(repository.claim(id, REQUEST_HASH, NOW)).isFalse();
    }

    /**
     * Verifies any other database error during a claim propagates unchanged.
     */
    @Test
    void otherClaimErrorPropagates() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException(OTHER_FAILURE);
        jdbc.failWith(failure);

        assertThatThrownBy(() -> repository.claim(id, REQUEST_HASH, NOW)).isSameAs(failure);
    }

    /**
     * Verifies the response is stored by the record's full primary key.
     */
    @Test
    void storeResponseUpdatesByPrimaryKey() {
        repository.storeResponse(id, RESPONSE_JSON);

        Update update = jdbc.single();
        assertThat(update.sql()).isEqualTo(UPDATE_IDEMPOTENCY_RESPONSE_SQL);
        assertThat(update.args().get(RESPONSE_ARG)).isEqualTo(RESPONSE_JSON);
        assertThat((byte[]) update.args().get(RESPONSE_BUSINESS_ID_ARG))
                .containsExactly(UuidBytes.toBytes(tenant.value()));
        assertThat(update.args().get(RESPONSE_OPERATION_ARG)).isEqualTo(OPERATION);
        assertThat(update.args().get(RESPONSE_KEY_ARG)).isEqualTo(KEY.value());
    }

    /**
     * Verifies the template is required.
     */
    @Test
    void constructorRejectsNullTemplate() {
        expectValidationFailure(() -> new IdempotencyRecordRepository(null));
    }
}
