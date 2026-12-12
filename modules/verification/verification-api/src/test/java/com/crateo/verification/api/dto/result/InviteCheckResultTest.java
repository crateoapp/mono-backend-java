package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.MSG_INVITE_CHECK_INCONSISTENT;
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
 * Unit tests for {@code InviteCheckResult}: its two factories, and the rule that {@code inviteId} and
 * {@code expiresAt} are set exactly when the token is valid.
 */
class InviteCheckResultTest {

    private static final UUID INVITE_ID = Ids.newId();
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-19T10:00:00Z");

    /**
     * Verifies {@code accepted} builds a valid result carrying the invite and the expiry.
     */
    @Test
    void acceptedCarriesInviteAndExpiry() {
        InviteCheckResult result = InviteCheckResult.accepted(INVITE_ID, EXPIRES_AT);

        assertThat(result.valid()).isTrue();
        assertThat(result.inviteId()).isEqualTo(INVITE_ID);
        assertThat(result.expiresAt()).isEqualTo(EXPIRES_AT);
    }

    /**
     * Verifies {@code refused} builds an invalid result with no invite and no expiry.
     */
    @Test
    void refusedHasNoInviteOrExpiry() {
        InviteCheckResult result = InviteCheckResult.refused();

        assertThat(result.valid()).isFalse();
        assertThat(result.inviteId()).isNull();
        assertThat(result.expiresAt()).isNull();
    }

    /**
     * Verifies a valid result missing its invite or its expiry, including through {@code accepted}, is rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsValidWithoutInviteOrExpiry() {
        String detail = String.format(MSG_INVITE_CHECK_INCONSISTENT, true);

        assertValidationFailure(() -> new InviteCheckResult(true, null, EXPIRES_AT), detail);
        assertValidationFailure(() -> new InviteCheckResult(true, INVITE_ID, null), detail);
        assertValidationFailure(() -> InviteCheckResult.accepted(null, EXPIRES_AT), detail);
        assertValidationFailure(() -> InviteCheckResult.accepted(INVITE_ID, null), detail);
    }

    /**
     * Verifies an invalid result carrying an invite or an expiry is rejected, since it would reveal what the token
     * was for.
     */
    @Test
    void rejectsInvalidWithInviteOrExpiry() {
        String detail = String.format(MSG_INVITE_CHECK_INCONSISTENT, false);

        assertValidationFailure(() -> new InviteCheckResult(false, INVITE_ID, null), detail);
        assertValidationFailure(() -> new InviteCheckResult(false, null, EXPIRES_AT), detail);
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
