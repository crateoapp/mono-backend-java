package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.MSG_TOKEN_CHECK_INCONSISTENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.time.Instant;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TokenCheckResult}: its two factories, and the rule that {@code expiresAt} is set exactly when
 * the token is valid.
 */
class TokenCheckResultTest {

    private static final Instant EXPIRES_AT = Instant.parse("2026-12-12T10:00:00Z");

    /**
     * Verifies {@code accepted} builds a valid result carrying the expiry.
     */
    @Test
    void acceptedCarriesExpiry() {
        TokenCheckResult result = TokenCheckResult.accepted(EXPIRES_AT);

        assertThat(result.valid()).isTrue();
        assertThat(result.expiresAt()).isEqualTo(EXPIRES_AT);
    }

    /**
     * Verifies {@code refused} builds an invalid result with no expiry.
     */
    @Test
    void refusedHasNoExpiry() {
        TokenCheckResult result = TokenCheckResult.refused();

        assertThat(result.valid()).isFalse();
        assertThat(result.expiresAt()).isNull();
    }

    /**
     * Verifies a valid result without an expiry, including {@code accepted(null)}, is rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsValidWithoutExpiry() {
        String detail = String.format(MSG_TOKEN_CHECK_INCONSISTENT, true);

        assertValidationFailure(() -> new TokenCheckResult(true, null), detail);
        assertValidationFailure(() -> TokenCheckResult.accepted(null), detail);
    }

    /**
     * Verifies an invalid result with an expiry is rejected, since it would reveal a token's lifetime.
     */
    @Test
    void rejectsInvalidWithExpiry() {
        assertValidationFailure(() -> new TokenCheckResult(false, EXPIRES_AT),
                String.format(MSG_TOKEN_CHECK_INCONSISTENT, false));
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    private static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
