package com.crateo.auth.core.util;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.constant.TokenConstants.TOKEN_HASH_BYTES;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HexFormat;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code Sha256}, against the published SHA-256 test vector for {@code "abc"}.
 */
class Sha256Test {

    private static final String ABC = "abc";
    private static final String ABC_SHA_256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    /**
     * Verifies {@code digest} returns the 32-byte SHA-256 of the UTF-8 text.
     */
    @Test
    void digestMatchesKnownVector() {
        assertThat(Sha256.digest(ABC)).hasSize(TOKEN_HASH_BYTES).isEqualTo(HexFormat.of().parseHex(ABC_SHA_256));
    }

    /**
     * Verifies {@code hex} is the lower-case hex of {@code digest}.
     */
    @Test
    void hexMatchesDigest() {
        assertThat(Sha256.hex(ABC)).isEqualTo(ABC_SHA_256);
        assertThat(Sha256.hex(EMAIL)).isEqualTo(HexFormat.of().formatHex(Sha256.digest(EMAIL)));
    }
}
