package com.crateo.verification.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_CHALLENGE_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StartEmailVerificationResult}.
 */
class StartEmailVerificationResultTest {

    private static final UUID CHALLENGE_ID = Ids.newId();
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-12T10:00:00Z");

    /**
     * Verifies the result keeps its challenge ID and expiry.
     */
    @Test
    void keepsComponents() {
        StartEmailVerificationResult result = new StartEmailVerificationResult(CHALLENGE_ID, EXPIRES_AT);

        assertThat(result.challengeId()).isEqualTo(CHALLENGE_ID);
        assertThat(result.expiresAt()).isEqualTo(EXPIRES_AT);
    }

    /**
     * Verifies a {@code null} challenge ID or expiry is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new StartEmailVerificationResult(null, EXPIRES_AT),
                String.format(MSG_REQUIRED, FIELD_CHALLENGE_ID));
        assertValidationFailure(() -> new StartEmailVerificationResult(CHALLENGE_ID, null),
                String.format(MSG_REQUIRED, FIELD_EXPIRES_AT));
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
