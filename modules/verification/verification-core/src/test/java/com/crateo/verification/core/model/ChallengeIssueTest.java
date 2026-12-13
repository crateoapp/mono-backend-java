package com.crateo.verification.core.model;

import static com.crateo.platform.contracts.Constants.FIELD_TOKEN_HASH;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_CHALLENGE_ID;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.assertValidationFailure;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.ChallengeConstants.CHALLENGE_ISSUE_TO_STRING_FORMAT;
import static com.crateo.verification.core.constant.ChallengeConstants.FIELD_IDEMPOTENT_REQUEST;
import static com.crateo.verification.core.constant.ChallengeConstants.FIELD_SUBJECT_ID;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_EMAIL_VERIFICATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.verification.api.enums.VerificationPurpose;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ChallengeIssue}: it refuses to exist with a missing component or a token hash of the wrong
 * length, compares and hashes {@code tokenHash} by content, and never shows the hash.
 */
class ChallengeIssueTest {

    private static final VerificationPurpose PURPOSE = VerificationPurpose.EMAIL_VERIFICATION;

    private final UUID challengeId = Ids.newId();
    private final UUID subjectId = Ids.newId();
    private final IdempotentRequest idempotentRequest = new IdempotentRequest(OPERATION_START_EMAIL_VERIFICATION,
            IdempotencyKey.of(Ids.newId()), startCommand(subjectId));
    private final ChallengeIssue issue = new ChallengeIssue(challengeId, PURPOSE, subjectId, TOKEN_HASH,
            idempotentRequest);

    /**
     * Verifies a {@code null} component is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new ChallengeIssue(null, PURPOSE, subjectId, TOKEN_HASH, idempotentRequest),
                String.format(MSG_REQUIRED, FIELD_CHALLENGE_ID));
        assertValidationFailure(() -> new ChallengeIssue(challengeId, null, subjectId, TOKEN_HASH, idempotentRequest),
                String.format(MSG_REQUIRED, FIELD_PURPOSE));
        assertValidationFailure(() -> new ChallengeIssue(challengeId, PURPOSE, null, TOKEN_HASH, idempotentRequest),
                String.format(MSG_REQUIRED, FIELD_SUBJECT_ID));
        assertValidationFailure(() -> new ChallengeIssue(challengeId, PURPOSE, subjectId, null, idempotentRequest),
                String.format(MSG_REQUIRED, FIELD_TOKEN_HASH));
        assertValidationFailure(() -> new ChallengeIssue(challengeId, PURPOSE, subjectId, TOKEN_HASH, null),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENT_REQUEST));
    }

    /**
     * Verifies a token hash one byte off {@code SHA_256_BYTES} either way is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsTokenHashOfWrongLength() {
        int shortLength = SHA_256_BYTES - 1;
        int longLength = SHA_256_BYTES + 1;
        byte[] shortHash = Arrays.copyOf(TOKEN_HASH, shortLength);
        byte[] longHash = Arrays.copyOf(TOKEN_HASH, longLength);

        assertValidationFailure(() -> new ChallengeIssue(challengeId, PURPOSE, subjectId, shortHash, idempotentRequest),
                String.format(MSG_BETWEEN, FIELD_TOKEN_HASH, SHA_256_BYTES, SHA_256_BYTES, shortLength));
        assertValidationFailure(() -> new ChallengeIssue(challengeId, PURPOSE, subjectId, longHash, idempotentRequest),
                String.format(MSG_BETWEEN, FIELD_TOKEN_HASH, SHA_256_BYTES, SHA_256_BYTES, longLength));
    }

    /**
     * Verifies two issues with equal components, the hashes in different arrays, are equal and hash alike.
     */
    @Test
    void equalByContent() {
        ChallengeIssue copy = new ChallengeIssue(challengeId, PURPOSE, subjectId, TOKEN_HASH.clone(),
                idempotentRequest);

        assertThat(copy).isEqualTo(issue).hasSameHashCodeAs(issue);
    }

    /**
     * Verifies an issue differs from one that changes any single component, and from an object of another type.
     */
    @Test
    void differsWhenAnyComponentDiffers() {
        byte[] otherHash = TOKEN_HASH.clone();
        otherHash[0]++;
        IdempotentRequest otherRequest = new IdempotentRequest(OPERATION_START_EMAIL_VERIFICATION,
                IdempotencyKey.of(Ids.newId()), startCommand(subjectId));
        Object notAnIssue = challengeId;

        assertThat(issue)
                .isNotEqualTo(new ChallengeIssue(Ids.newId(), PURPOSE, subjectId, TOKEN_HASH, idempotentRequest))
                .isNotEqualTo(new ChallengeIssue(challengeId, VerificationPurpose.INVITE, subjectId, TOKEN_HASH,
                        idempotentRequest))
                .isNotEqualTo(new ChallengeIssue(challengeId, PURPOSE, Ids.newId(), TOKEN_HASH, idempotentRequest))
                .isNotEqualTo(new ChallengeIssue(challengeId, PURPOSE, subjectId, otherHash, idempotentRequest))
                .isNotEqualTo(new ChallengeIssue(challengeId, PURPOSE, subjectId, TOKEN_HASH, otherRequest))
                .isNotEqualTo(notAnIssue);
    }

    /**
     * Verifies {@code toString} shows every component but the token hash.
     */
    @Test
    void toStringOmitsTokenHash() {
        assertThat(issue).hasToString(String.format(CHALLENGE_ISSUE_TO_STRING_FORMAT, challengeId, PURPOSE,
                subjectId, idempotentRequest));
    }
}
