package com.crateo.auth.core.util;

import static com.crateo.auth.core.constant.TokenConstants.REFRESH_TOKEN_BYTES;

import jakarta.validation.constraints.NotBlank;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Makes and hashes refresh tokens: 256 random bits as base64url text (43 characters). The randomness makes guessing
 * hopeless, so a plain SHA-256 is enough to store; no salt or slow hash is needed.
 */
public final class RefreshTokenCodec {

    /** Thread-safe, and seeded by the platform's strongest source. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Not instantiable.
     */
    private RefreshTokenCodec() {
    }

    /**
     * Makes a new token.
     *
     * @return the token text, sent to the client and never stored
     */
    public static String newToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Returns the hash stored for {@code token}.
     *
     * @param token the token text
     * @return its 32-byte SHA-256
     */
    public static byte[] hash(@NotBlank String token) {
        return Sha256.digest(token);
    }
}
