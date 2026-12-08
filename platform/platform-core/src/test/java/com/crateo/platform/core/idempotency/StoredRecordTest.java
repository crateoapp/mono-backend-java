package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.STORED_RECORD_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HexFormat;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code StoredRecord}'s {@code equals}, {@code hashCode} and {@code toString}, which use the hash's bytes rather
 * than the array's identity.
 */
class StoredRecordTest {

    private static final byte[] HASH = {1, 2, 3};
    private static final byte[] OTHER_HASH = {9, 9, 9};
    private static final String RESPONSE = "{\"quantity\":12}";
    private static final String OTHER_RESPONSE = "{\"quantity\":3}";
    private static final Object NOT_A_RECORD = RESPONSE;

    /**
     * Verifies two records with equal hash bytes (in different arrays) and equal responses are equal, with equal hash
     * codes.
     */
    @Test
    void equalContentIsEqual() {
        StoredRecord first = new StoredRecord(HASH.clone(), RESPONSE);
        StoredRecord second = new StoredRecord(HASH.clone(), RESPONSE);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    /**
     * Verifies a missing response on both sides still compares equal.
     */
    @Test
    void bothResponsesMissingIsEqual() {
        assertThat(new StoredRecord(HASH.clone(), null)).isEqualTo(new StoredRecord(HASH.clone(), null));
    }

    /**
     * Verifies a different hash, a different response, a response missing on one side, and a non-record are all not
     * equal.
     */
    @Test
    void differencesAreNotEqual() {
        StoredRecord stored = new StoredRecord(HASH, RESPONSE);

        assertThat(stored)
                .isNotEqualTo(new StoredRecord(OTHER_HASH, RESPONSE))
                .isNotEqualTo(new StoredRecord(HASH, OTHER_RESPONSE))
                .isNotEqualTo(new StoredRecord(HASH, null))
                .isNotEqualTo(NOT_A_RECORD)
                .isNotEqualTo(null);
    }

    /**
     * Verifies {@code toString} shows the hash as hex and the response.
     */
    @Test
    void toStringShowsHashAsHex() {
        assertThat(new StoredRecord(HASH, RESPONSE))
                .hasToString(String.format(STORED_RECORD_FORMAT, HexFormat.of().formatHex(HASH), RESPONSE));
    }
}
