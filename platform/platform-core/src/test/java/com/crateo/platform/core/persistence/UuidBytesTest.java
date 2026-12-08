package com.crateo.platform.core.persistence;

import static com.crateo.platform.core.persistence.PersistenceConstants.UUID_BYTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests {@code UuidBytes}: the byte order matches the UUID's canonical form, conversions round-trip, and bad input is
 * rejected with {@code COMMON_VALIDATION_FAILED}.
 */
class UuidBytesTest {

    private static final UUID ORDERED = UUID.fromString("00010203-0405-0607-0809-0a0b0c0d0e0f");
    private static final byte[] ORDERED_BYTES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15};

    /**
     * Verifies the bytes are the canonical hex digits in order, most significant first.
     */
    @Test
    void toBytesIsMostSignificantFirst() {
        assertThat(UuidBytes.toBytes(ORDERED)).hasSize(UUID_BYTES).containsExactly(ORDERED_BYTES);
    }

    /**
     * Verifies {@code fromBytes} reads the same order back.
     */
    @Test
    void fromBytesReadsMostSignificantFirst() {
        assertThat(UuidBytes.fromBytes(ORDERED_BYTES)).isEqualTo(ORDERED);
    }

    /**
     * Verifies a UUIDv7 survives a round trip.
     */
    @Test
    void roundTrips() {
        UUID id = Ids.newId();

        assertThat(UuidBytes.fromBytes(UuidBytes.toBytes(id))).isEqualTo(id);
    }

    /**
     * Verifies a {@code null} UUID is rejected.
     */
    @Test
    void toBytesRejectsNull() {
        expectValidationFailure(() -> UuidBytes.toBytes(null));
    }

    /**
     * Verifies {@code null} bytes are rejected.
     */
    @Test
    void fromBytesRejectsNull() {
        expectValidationFailure(() -> UuidBytes.fromBytes(null));
    }

    /**
     * Verifies anything but 16 bytes is rejected.
     *
     * @param length the wrong length
     */
    @ParameterizedTest
    @ValueSource(ints = {0, UUID_BYTES - 1, UUID_BYTES + 1})
    void fromBytesRejectsWrongLength(int length) {
        expectValidationFailure(() -> UuidBytes.fromBytes(new byte[length]));
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call with an invalid argument
     */
    private static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
