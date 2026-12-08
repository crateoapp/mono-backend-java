package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.MSG_NO_DIGEST;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.BLANK;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.LOCATION;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.PRODUCT;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.QUANTITY;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.SHA_256_BYTES;
import static com.crateo.platform.core.idempotency.IdempotencyTestFixtures.request;
import static com.crateo.platform.core.testsupport.TestSupport.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.core.idempotency.IdempotencyTestFixtures.IssueStock;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests {@code RequestHasher}: equal requests hash equally whatever their map order, different requests differ, the
 * application mapper is left untouched, and bad arguments or a missing algorithm fail clearly.
 */
class RequestHasherTest {

    private static final String OTHER_PRODUCT = "beans-25kg";
    private static final long OTHER_QUANTITY = 3L;
    private static final String NO_SUCH_ALGORITHM = "NO-SUCH-DIGEST";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RequestHasher hasher = new RequestHasher(jsonMapper);

    /**
     * Verifies the hash is SHA-256 sized and the same for equal requests.
     */
    @Test
    void equalRequestsHashEqually() {
        assertThat(hasher.hash(request())).hasSize(SHA_256_BYTES).containsExactly(hasher.hash(request()));
    }

    /**
     * Verifies map entries are sorted before hashing, so insertion order does not change the hash.
     */
    @Test
    void mapOrderDoesNotMatter() {
        Map<String, Long> forward = new LinkedHashMap<>();
        forward.put(PRODUCT, QUANTITY);
        forward.put(OTHER_PRODUCT, OTHER_QUANTITY);
        Map<String, Long> backward = new LinkedHashMap<>();
        backward.put(OTHER_PRODUCT, OTHER_QUANTITY);
        backward.put(PRODUCT, QUANTITY);

        assertThat(hasher.hash(new IssueStock(LOCATION, forward)))
                .containsExactly(hasher.hash(new IssueStock(LOCATION, backward)));
    }

    /**
     * Verifies a different request gives a different hash.
     */
    @Test
    void differentRequestsHashDifferently() {
        assertThat(hasher.hash(new IssueStock(LOCATION, Map.of(PRODUCT, OTHER_QUANTITY))))
                .isNotEqualTo(hasher.hash(request()));
    }

    /**
     * Verifies the hasher works on a copy: the application's mapper keeps its own settings.
     */
    @Test
    void leavesApplicationMapperUnchanged() {
        assertThat(jsonMapper.isEnabled(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS))
                .isFalse();
    }

    /**
     * Verifies a missing algorithm fails with {@code IllegalStateException}, naming it and keeping the cause.
     */
    @Test
    void missingAlgorithmFails() {
        RequestHasher broken = new RequestHasher(jsonMapper, NO_SUCH_ALGORITHM);
        IssueStock command = request();

        assertThatThrownBy(() -> broken.hash(command))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_NO_DIGEST, NO_SUCH_ALGORITHM))
                .hasCauseInstanceOf(NoSuchAlgorithmException.class);
    }

    /**
     * Verifies a {@code null} request is rejected.
     */
    @Test
    void rejectsNullRequest() {
        expectValidationFailure(() -> hasher.hash(null));
    }

    /**
     * Verifies the mapper is required by both constructors and the algorithm must not be blank.
     */
    @Test
    void constructorsRejectMissingArguments() {
        expectValidationFailure(() -> new RequestHasher(null));
        expectValidationFailure(() -> new RequestHasher(null, NO_SUCH_ALGORITHM));
        expectValidationFailure(() -> new RequestHasher(jsonMapper, BLANK));
    }
}
