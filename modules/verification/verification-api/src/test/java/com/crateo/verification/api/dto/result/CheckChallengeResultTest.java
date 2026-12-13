package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.MSG_TOKEN_CHECK_INCONSISTENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CheckChallengeResult}: its two factories, and the rule that {@code subjectId} and
 * {@code expiresAt} are set exactly when the token is valid.
 */
class CheckChallengeResultTest {

    private static final UUID SUBJECT_ID = UUID.fromString("0193a5b0-0000-7000-8000-000000000001");
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-12T10:00:00Z");

    /**
     * Verifies {@code accepted} builds a valid result carrying the subject and expiry.
     */
    @Test
    void acceptedCarriesSubjectAndExpiry() {
        CheckChallengeResult result = CheckChallengeResult.accepted(SUBJECT_ID, EXPIRES_AT);

        assertThat(result.valid()).isTrue();
        assertThat(result.subjectId()).isEqualTo(SUBJECT_ID);
        assertThat(result.expiresAt()).isEqualTo(EXPIRES_AT);
    }

    /**
     * Verifies {@code refused} builds an invalid result with no subject or expiry.
     */
    @Test
    void refusedHasNoSubjectOrExpiry() {
        CheckChallengeResult result = CheckChallengeResult.refused();

        assertThat(result.valid()).isFalse();
        assertThat(result.subjectId()).isNull();
        assertThat(result.expiresAt()).isNull();
    }

    /**
     * Verifies a valid result missing its subject or expiry, including through {@code accepted}, is rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsValidWithoutSubjectOrExpiry() {
        String detail = String.format(MSG_TOKEN_CHECK_INCONSISTENT, true);

        assertValidationFailure(() -> new CheckChallengeResult(true, null, EXPIRES_AT), detail);
        assertValidationFailure(() -> new CheckChallengeResult(true, SUBJECT_ID, null), detail);
        assertValidationFailure(() -> CheckChallengeResult.accepted(null, EXPIRES_AT), detail);
        assertValidationFailure(() -> CheckChallengeResult.accepted(SUBJECT_ID, null), detail);
    }

    /**
     * Verifies an invalid result with a subject or an expiry is rejected, since it would reveal the token's owner or
     * lifetime.
     */
    @Test
    void rejectsInvalidWithSubjectOrExpiry() {
        String detail = String.format(MSG_TOKEN_CHECK_INCONSISTENT, false);

        assertValidationFailure(() -> new CheckChallengeResult(false, SUBJECT_ID, null), detail);
        assertValidationFailure(() -> new CheckChallengeResult(false, null, EXPIRES_AT), detail);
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
