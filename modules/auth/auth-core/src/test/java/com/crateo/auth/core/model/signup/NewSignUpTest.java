package com.crateo.auth.core.model.signup;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.signup.SignUpConstants.NEW_SIGN_UP_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.model.user.UserIdentity;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NewSignUp}: the checks its constructor makes, since Bean Validation doesn't run when it is
 * built, and the {@code toString} that hides the business name and the password hash.
 */
class NewSignUpTest {

    private static final String BLANK = " ";
    private static final String NAME_LETTER = "a";

    /**
     * Verifies a blank or too-long business name, a missing identity and a blank password hash are refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesInvalidParts() {
        String longName = NAME_LETTER.repeat(MAX_BUSINESS_NAME_LENGTH + 1);

        assertValidationFailure(() -> new NewSignUp(BLANK, identity(EMAIL), PASSWORD_HASH),
                String.format(MSG_BLANK, FIELD_BUSINESS_NAME));
        assertValidationFailure(() -> new NewSignUp(longName, identity(EMAIL), PASSWORD_HASH),
                String.format(MSG_MAX_LENGTH, FIELD_BUSINESS_NAME, MAX_BUSINESS_NAME_LENGTH, longName.length()));
        assertValidationFailure(() -> new NewSignUp(BUSINESS_NAME, null, PASSWORD_HASH),
                String.format(MSG_REQUIRED, FIELD_IDENTITY));
        assertValidationFailure(() -> new NewSignUp(BUSINESS_NAME, identity(EMAIL), BLANK),
                String.format(MSG_BLANK, FIELD_PASSWORD_HASH));
    }

    /**
     * Verifies {@code toString} shows only the masked identity, never the business name or the password hash.
     */
    @Test
    void toStringHidesNameAndHash() {
        UserIdentity identity = identity(EMAIL);

        assertThat(new NewSignUp(BUSINESS_NAME, identity, PASSWORD_HASH).toString())
                .isEqualTo(String.format(NEW_SIGN_UP_TO_STRING_FORMAT, identity))
                .doesNotContain(BUSINESS_NAME, PASSWORD_HASH, EMAIL);
    }
}
