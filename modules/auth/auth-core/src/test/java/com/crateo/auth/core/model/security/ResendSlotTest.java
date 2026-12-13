package com.crateo.auth.core.model.security;

import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.FIELD_UNTIL_NEXT;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ResendSlot}: the check on {@code untilNext}.
 */
class ResendSlotTest {

    /**
     * Verifies a {@code null} {@code untilNext} is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullUntilNext() {
        assertValidationFailure(() -> new ResendSlot(true, null), String.format(MSG_REQUIRED, FIELD_UNTIL_NEXT));
    }
}
