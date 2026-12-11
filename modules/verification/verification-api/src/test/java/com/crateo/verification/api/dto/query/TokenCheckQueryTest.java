package com.crateo.verification.api.dto.query;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.TOKEN_CHECK_QUERY_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.verification.api.enums.VerificationPurpose;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code TokenCheckQuery}: the required purpose, the token's presence and length, and the
 * {@code toString} that never shows the token.
 */
class TokenCheckQueryTest {

    private static final VerificationPurpose PURPOSE = VerificationPurpose.EMAIL_VERIFICATION;
    /** Obviously fake and low-entropy, so secret scanners don't take it for a real token. */
    private static final String TOKEN = "test-verification-token";
    private static final String TOKEN_CHARACTER = "t";

    /**
     * Verifies a valid query keeps its purpose and token.
     */
    @Test
    void keepsComponents() {
        TokenCheckQuery query = new TokenCheckQuery(PURPOSE, TOKEN);

        assertThat(query.purpose()).isEqualTo(PURPOSE);
        assertThat(query.token()).isEqualTo(TOKEN);
    }

    /**
     * Verifies a {@code null} purpose is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullPurpose() {
        assertValidationFailure(() -> new TokenCheckQuery(null, TOKEN), String.format(MSG_REQUIRED, FIELD_PURPOSE));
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
        assertValidationFailure(() -> new TokenCheckQuery(PURPOSE, token), String.format(MSG_BLANK, FIELD_TOKEN));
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

        assertThat(new TokenCheckQuery(PURPOSE, longest).token()).isEqualTo(longest);
        assertValidationFailure(() -> new TokenCheckQuery(PURPOSE, tooLong),
                String.format(MSG_MAX_LENGTH, FIELD_TOKEN, MAX_TOKEN_LENGTH, over));
    }

    /**
     * Verifies {@code toString} shows the purpose only, never the token.
     */
    @Test
    void toStringHidesToken() {
        TokenCheckQuery query = new TokenCheckQuery(PURPOSE, TOKEN);

        assertThat(query).hasToString(String.format(TOKEN_CHECK_QUERY_TO_STRING_FORMAT, PURPOSE));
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
