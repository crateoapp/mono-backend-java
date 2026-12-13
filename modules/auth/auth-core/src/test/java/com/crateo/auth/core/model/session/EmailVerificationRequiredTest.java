package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.FIELD_RESEND_AVAILABLE_AT;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;

import com.crateo.auth.core.model.session.SignInResult.EmailVerificationRequired;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SignInResult.EmailVerificationRequired}: the check on {@code resendAvailableAt}.
 */
class EmailVerificationRequiredTest {

    /**
     * Verifies a {@code null} {@code resendAvailableAt} is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullResendAvailableAt() {
        assertValidationFailure(() -> new EmailVerificationRequired(true, null),
                String.format(MSG_REQUIRED, FIELD_RESEND_AVAILABLE_AT));
    }
}
