package com.crateo.verification.core.model;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_REQUEST;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MAX_OPERATION_LENGTH;
import static com.crateo.verification.core.VerificationTestFixtures.assertValidationFailure;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_VERIFY_EMAIL;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code IdempotentRequest}: it keeps its components and refuses to exist with a missing one or an
 * operation too long for its column.
 */
class IdempotentRequestTest {

    private static final String SPACE = " ";
    private static final char FILLER = 'x';

    private final IdempotencyKey key = IdempotencyKey.of(Ids.newId());
    private final StartEmailVerificationCommand command = startCommand(Ids.newId());

    /**
     * Verifies the request keeps its operation, key and request.
     */
    @Test
    void keepsComponents() {
        IdempotentRequest request = new IdempotentRequest(OPERATION_VERIFY_EMAIL, key, command);

        assertThat(request.operation()).isEqualTo(OPERATION_VERIFY_EMAIL);
        assertThat(request.idempotencyKey()).isEqualTo(key);
        assertThat(request.request()).isEqualTo(command);
    }

    /**
     * Verifies a {@code null} or blank operation is rejected with {@code MSG_BLANK}, and one longer than
     * {@code MAX_OPERATION_LENGTH} with {@code MSG_MAX_LENGTH}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidOperation() {
        String tooLong = StringUtils.repeat(FILLER, MAX_OPERATION_LENGTH + 1);

        assertValidationFailure(() -> new IdempotentRequest(null, key, command),
                String.format(MSG_BLANK, FIELD_OPERATION));
        assertValidationFailure(() -> new IdempotentRequest(SPACE, key, command),
                String.format(MSG_BLANK, FIELD_OPERATION));
        assertValidationFailure(() -> new IdempotentRequest(tooLong, key, command),
                String.format(MSG_MAX_LENGTH, FIELD_OPERATION, MAX_OPERATION_LENGTH, tooLong.length()));
    }

    /**
     * Verifies a {@code null} key or request is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullKeyOrRequest() {
        assertValidationFailure(() -> new IdempotentRequest(OPERATION_VERIFY_EMAIL, null, command),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new IdempotentRequest(OPERATION_VERIFY_EMAIL, key, null),
                String.format(MSG_REQUIRED, FIELD_REQUEST));
    }
}
