package com.crateo.verification.core.component;

import static com.crateo.verification.core.constant.ChallengeConstants.TOKEN_BYTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code VerificationTokens}: a token is {@code TOKEN_BYTES} bytes from the random source,
 * base64url-encoded without padding, and two tokens from a real source differ.
 */
class VerificationTokensTest {

    /** {@code TOKEN_BYTES} (32) in base64 without padding. */
    private static final int TOKEN_LENGTH = 43;
    private static final String URL_SAFE_REGEX = "[A-Za-z0-9_-]+";
    private static final byte FILL = (byte) 0xFB;

    /**
     * Verifies the token encodes exactly the bytes the random source gave, as 43 URL-safe characters with no padding.
     */
    @Test
    void encodesRandomBytesUrlSafe() {
        SecureRandom secureRandom = mock(SecureRandom.class);
        doAnswer(invocation -> {
            Arrays.fill(invocation.<byte[]>getArgument(0), FILL);
            return null;
        }).when(secureRandom).nextBytes(any(byte[].class));
        byte[] expected = new byte[TOKEN_BYTES];
        Arrays.fill(expected, FILL);

        String token = new VerificationTokens(secureRandom).generate();

        assertThat(token).hasSize(TOKEN_LENGTH).matches(URL_SAFE_REGEX);
        assertThat(Base64.getUrlDecoder().decode(token)).isEqualTo(expected);
    }

    /**
     * Verifies two tokens from a real random source differ.
     */
    @Test
    void generatesDistinctTokens() {
        VerificationTokens verificationTokens = new VerificationTokens(new SecureRandom());

        assertThat(verificationTokens.generate()).isNotEqualTo(verificationTokens.generate());
    }
}
