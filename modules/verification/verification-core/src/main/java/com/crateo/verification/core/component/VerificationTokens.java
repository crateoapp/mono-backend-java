package com.crateo.verification.core.component;

import static com.crateo.verification.core.constant.ChallengeConstants.TOKEN_BYTES;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_SECURE_RANDOM;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Generates verification tokens. A token is {@code TOKEN_BYTES} random bytes, base64url-encoded without padding, so it
 * fits in a URL unescaped. Only its SHA-256 is ever stored.
 */
@Component
public class VerificationTokens {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom secureRandom;

    /**
     * Creates the generator.
     *
     * @param secureRandom the strong random source tokens come from
     */
    public VerificationTokens(@Qualifier(VERIFICATION_SECURE_RANDOM) SecureRandom secureRandom) {
        this.secureRandom = secureRandom;
    }

    /**
     * Returns a new token: {@code TOKEN_BYTES} bytes from the random source, base64url without padding (43
     * characters). Thread-safe, since {@code SecureRandom} is.
     *
     * @return the token
     */
    public String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return ENCODER.encodeToString(bytes);
    }
}
