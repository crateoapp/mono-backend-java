package com.crateo.verification.core.entity;

import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;
import static com.crateo.platform.contracts.Constants.FIELD_TOKEN_HASH;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.constant.ChallengeConstants.FIELD_SUBJECT_ID;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.verification.api.enums.VerificationPurpose;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code VerificationChallenge}: a new challenge is open with every value as given, its token hash is
 * copied in and out, and the constructor rejects missing values and a hash of the wrong length.
 */
class VerificationChallengeTest {

    private static final VerificationPurpose PURPOSE = VerificationPurpose.EMAIL_VERIFICATION;
    private static final Instant EXPIRES_AT = NOW.plus(TTL);
    private static final byte CHANGED_BYTE = 1;

    private final UUID id = Ids.newId();
    private final UUID subjectId = Ids.newId();

    /**
     * Verifies a new challenge keeps every value, is neither used nor replaced, and is new to JPA.
     */
    @Test
    void createsOpenChallenge() {
        VerificationChallenge challenge =
                new VerificationChallenge(id, NOW, subjectId, EXPIRES_AT, TOKEN_HASH, PURPOSE);

        assertThat(challenge.getId()).isEqualTo(id);
        assertThat(challenge.getPurpose()).isEqualTo(PURPOSE);
        assertThat(challenge.getSubjectId()).isEqualTo(subjectId);
        assertThat(challenge.getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(challenge.getExpiresAt()).isEqualTo(EXPIRES_AT);
        assertThat(challenge.getCreatedAt()).isEqualTo(NOW);
        assertThat(challenge.getConsumedAt()).isNull();
        assertThat(challenge.getRevokedAt()).isNull();
        assertThat(challenge.isNew()).isTrue();
    }

    /**
     * Verifies the hash is copied on the way in and on the way out, so neither the caller's array nor the returned
     * one can change the challenge.
     */
    @Test
    void copiesTokenHash() {
        byte[] given = TOKEN_HASH.clone();
        VerificationChallenge challenge = new VerificationChallenge(id, NOW, subjectId, EXPIRES_AT, given, PURPOSE);

        given[0] ^= CHANGED_BYTE;
        challenge.getTokenHash()[0] ^= CHANGED_BYTE;

        assertThat(challenge.getTokenHash()).isEqualTo(TOKEN_HASH);
    }

    /**
     * Verifies each {@code null} argument is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new VerificationChallenge(null, NOW, subjectId, EXPIRES_AT, TOKEN_HASH, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new VerificationChallenge(id, null, subjectId, EXPIRES_AT, TOKEN_HASH, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new VerificationChallenge(id, NOW, null, EXPIRES_AT, TOKEN_HASH, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_SUBJECT_ID));
        assertValidationFailure(() -> new VerificationChallenge(id, NOW, subjectId, null, TOKEN_HASH, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_EXPIRES_AT));
        assertValidationFailure(() -> new VerificationChallenge(id, NOW, subjectId, EXPIRES_AT, null, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_TOKEN_HASH));
        assertValidationFailure(() -> new VerificationChallenge(id, NOW, subjectId, EXPIRES_AT, TOKEN_HASH, null),
                String.format(MSG_REQUIRED, FIELD_PURPOSE));
    }

    /**
     * Verifies a hash one byte short or one byte long of {@code SHA_256_BYTES} is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsHashOfWrongLength() {
        int shortLength = SHA_256_BYTES - 1;
        int longLength = SHA_256_BYTES + 1;
        byte[] shortHash = Arrays.copyOf(TOKEN_HASH, shortLength);
        byte[] longHash = Arrays.copyOf(TOKEN_HASH, longLength);

        assertValidationFailure(() -> new VerificationChallenge(id, NOW, subjectId, EXPIRES_AT, shortHash, PURPOSE),
                String.format(MSG_BETWEEN, FIELD_TOKEN_HASH, SHA_256_BYTES, SHA_256_BYTES, shortLength));
        assertValidationFailure(() -> new VerificationChallenge(id, NOW, subjectId, EXPIRES_AT, longHash, PURPOSE),
                String.format(MSG_BETWEEN, FIELD_TOKEN_HASH, SHA_256_BYTES, SHA_256_BYTES, longLength));
    }
}
