package com.crateo.verification.api.dto.query;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.INVITE_CHECK_QUERY_TO_STRING;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code InviteCheckQuery}: the token's presence and length, and the {@code toString} that never shows
 * the token.
 */
class InviteCheckQueryTest {

    /** Obviously fake and low-entropy, so secret scanners don't take it for a real token. */
    private static final String TOKEN = "test-invite-token";
    private static final String TOKEN_CHARACTER = "t";

    /**
     * Verifies a valid query keeps its token.
     */
    @Test
    void keepsToken() {
        assertThat(new InviteCheckQuery(TOKEN).token()).isEqualTo(TOKEN);
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only token is rejected with {@code MSG_BLANK}.
     *
     * @param token the blank token
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankToken(String token) {
        assertValidationFailure(() -> new InviteCheckQuery(token), String.format(MSG_BLANK, FIELD_TOKEN));
    }

    /**
     * Verifies a token exactly {@code MAX_TOKEN_LENGTH} long is accepted, and one character more is rejected with
     * {@code MSG_MAX_LENGTH}.
     */
    @Test
    void limitsTokenLength() {
        int over = MAX_TOKEN_LENGTH + 1;
        String longest = TOKEN_CHARACTER.repeat(MAX_TOKEN_LENGTH);
        String tooLong = TOKEN_CHARACTER.repeat(over);

        assertThat(new InviteCheckQuery(longest).token()).isEqualTo(longest);
        assertValidationFailure(() -> new InviteCheckQuery(tooLong),
                String.format(MSG_MAX_LENGTH, FIELD_TOKEN, MAX_TOKEN_LENGTH, over));
    }

    /**
     * Verifies {@code toString} never shows the token.
     */
    @Test
    void toStringHidesToken() {
        InviteCheckQuery query = new InviteCheckQuery(TOKEN);

        assertThat(query).hasToString(INVITE_CHECK_QUERY_TO_STRING);
        assertThat(query.toString()).doesNotContain(TOKEN);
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
