package com.crateo.platform.contracts.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code Ids}: identifiers are UUIDv7, carry the creation time and sort in creation order.
 */
class IdsTest {

    private static final int UUID_VERSION_7 = 7;
    private static final int IETF_VARIANT = 2;
    private static final int TIMESTAMP_SHIFT = 16;
    private static final int SAMPLE_SIZE = 10_000;

    /**
     * Verifies {@code newId} returns a version 7, IETF-variant UUID.
     */
    @Test
    void newIdIsUuidV7() {
        UUID id = Ids.newId();

        assertThat(id.version()).isEqualTo(UUID_VERSION_7);
        assertThat(id.variant()).isEqualTo(IETF_VARIANT);
    }

    /**
     * Verifies the first 48 bits of {@code newId} are the creation time in Unix milliseconds.
     */
    @Test
    void newIdEmbedsCreationTime() {
        long before = System.currentTimeMillis();
        UUID id = Ids.newId();
        long after = System.currentTimeMillis();

        assertThat(id.getMostSignificantBits() >>> TIMESTAMP_SHIFT).isBetween(before, after);
    }

    /**
     * Verifies successive IDs are unique and sort in creation order, which keeps B-tree inserts sequential.
     */
    @Test
    void successiveIdsAreUniqueAndOrdered() {
        List<UUID> ids = IntStream.range(0, SAMPLE_SIZE).mapToObj(index -> Ids.newId()).toList();

        assertThat(new HashSet<>(ids)).hasSize(SAMPLE_SIZE);
        assertThat(ids.stream().map(UUID::toString).toList()).isSorted();
    }
}
