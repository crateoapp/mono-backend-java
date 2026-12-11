package com.crateo.verification.api;

import static com.crateo.verification.api.VerificationApiConstants.VERIFICATION_ERROR_MODULE;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code VerificationErrorCode}: its module prefix and HTTP status.
 */
class VerificationErrorCodeTest {

    /**
     * Verifies {@code TOKEN_INVALID} belongs to VerificationModule and is reported as {@code 400}.
     */
    @Test
    void tokenInvalidIsABadRequest() {
        assertThat(VerificationErrorCode.TOKEN_INVALID.module()).isEqualTo(VERIFICATION_ERROR_MODULE);
        assertThat(VerificationErrorCode.TOKEN_INVALID.httpStatus()).isEqualTo(HTTP_BAD_REQUEST);
    }
}
