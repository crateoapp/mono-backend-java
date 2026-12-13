package com.crateo.verification.core.model;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.assertValidationFailure;
import static com.crateo.verification.core.constant.ChallengeConstants.CHALLENGE_USE_TO_STRING_FORMAT;
import static com.crateo.verification.core.constant.ChallengeConstants.MSG_IDEMPOTENT_REQUEST_MISMATCH;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_VERIFY_EMAIL;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.enums.VerificationPurpose;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ChallengeUse}: its two factories, the rule that {@code idempotentRequest} is set exactly when
 * {@code runIdempotently}, the token checks, and a {@code toString} without the token.
 */
class ChallengeUseTest {

    private static final String SPACE = " ";
    private static final char FILLER = 'x';
    private static final VerificationPurpose PURPOSE = VerificationPurpose.EMAIL_VERIFICATION;

    private final VerifyEmailCommand command = new VerifyEmailCommand(IdempotencyKey.of(Ids.newId()), TOKEN);
    private final IdempotentRequest idempotentRequest =
            new IdempotentRequest(OPERATION_VERIFY_EMAIL, command.idempotencyKey(), command);

    /**
     * Verifies {@code once} builds a use with no idempotency.
     */
    @Test
    void onceRunsWithoutIdempotency() {
        ChallengeUse use = ChallengeUse.once(TOKEN, VerificationPurpose.PASSWORD_RESET);

        assertThat(use.purpose()).isEqualTo(VerificationPurpose.PASSWORD_RESET);
        assertThat(use.token()).isEqualTo(TOKEN);
        assertThat(use.runIdempotently()).isFalse();
        assertThat(use.idempotentRequest()).isNull();
    }

    /**
     * Verifies {@code idempotent} builds a use that carries its request.
     */
    @Test
    void idempotentCarriesItsRequest() {
        ChallengeUse use = ChallengeUse.idempotent(TOKEN, PURPOSE, idempotentRequest);

        assertThat(use.purpose()).isEqualTo(PURPOSE);
        assertThat(use.token()).isEqualTo(TOKEN);
        assertThat(use.runIdempotently()).isTrue();
        assertThat(use.idempotentRequest()).isEqualTo(idempotentRequest);
    }

    /**
     * Verifies an idempotent use without a request, or a use run once with one, is rejected with
     * {@code MSG_IDEMPOTENT_REQUEST_MISMATCH}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsRequestNotMatchingTheFlag() {
        assertValidationFailure(() -> ChallengeUse.idempotent(TOKEN, PURPOSE, null),
                String.format(MSG_IDEMPOTENT_REQUEST_MISMATCH, true));
        assertValidationFailure(() -> new ChallengeUse(PURPOSE, TOKEN, false, idempotentRequest),
                String.format(MSG_IDEMPOTENT_REQUEST_MISMATCH, false));
    }

    /**
     * Verifies a {@code null} purpose is rejected with {@code MSG_REQUIRED}, a {@code null} or blank token with
     * {@code MSG_BLANK}, and a token longer than {@code MAX_TOKEN_LENGTH} with {@code MSG_MAX_LENGTH}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidPurposeOrToken() {
        String tooLong = StringUtils.repeat(FILLER, MAX_TOKEN_LENGTH + 1);

        assertValidationFailure(() -> ChallengeUse.once(TOKEN, null), String.format(MSG_REQUIRED, FIELD_PURPOSE));
        assertValidationFailure(() -> ChallengeUse.once(null, PURPOSE), String.format(MSG_BLANK, FIELD_TOKEN));
        assertValidationFailure(() -> ChallengeUse.once(SPACE, PURPOSE), String.format(MSG_BLANK, FIELD_TOKEN));
        assertValidationFailure(() -> ChallengeUse.once(tooLong, PURPOSE),
                String.format(MSG_MAX_LENGTH, FIELD_TOKEN, MAX_TOKEN_LENGTH, tooLong.length()));
    }

    /**
     * Verifies {@code toString} shows the purpose, flag and request but never the token.
     */
    @Test
    void toStringOmitsToken() {
        ChallengeUse use = ChallengeUse.idempotent(TOKEN, PURPOSE, idempotentRequest);

        assertThat(use).hasToString(String.format(CHALLENGE_USE_TO_STRING_FORMAT, PURPOSE, true, idempotentRequest));
        assertThat(use.toString()).doesNotContain(TOKEN);
    }
}
