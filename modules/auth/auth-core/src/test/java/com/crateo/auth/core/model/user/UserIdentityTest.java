package com.crateo.auth.core.model.user;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_OTHER_NAMES;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_LAST_NAME_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_OTHER_NAMES_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.USER_IDENTITY_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_FIRST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_LAST_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.util.Emails;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code UserIdentity}: the checks its constructor makes, since Bean Validation doesn't run when it is
 * built, {@code trimmed}, and the masked {@code toString}.
 */
class UserIdentityTest {

    private static final String BLANK = " ";
    private static final String NAME_LETTER = "a";
    private static final String NOT_AN_EMAIL = "not-an-email";
    private static final String PADDED_FORMAT = "  %s ";

    /**
     * Verifies a blank first or last name, or a blank or misshapen email, is refused.
     */
    @Test
    void refusesBlankOrMisshapenParts() {
        assertValidationFailure(() -> new UserIdentity(BLANK, LAST_NAME, null, EMAIL),
                String.format(MSG_BLANK, FIELD_FIRST_NAME));
        assertValidationFailure(() -> new UserIdentity(FIRST_NAME, BLANK, null, EMAIL),
                String.format(MSG_BLANK, FIELD_LAST_NAME));
        assertValidationFailure(() -> new UserIdentity(FIRST_NAME, LAST_NAME, null, BLANK),
                String.format(MSG_BLANK, FIELD_EMAIL));
        assertValidationFailure(() -> new UserIdentity(FIRST_NAME, LAST_NAME, null, NOT_AN_EMAIL),
                String.format(MSG_INVALID_FORMAT, FIELD_EMAIL));
    }

    /**
     * Verifies every name longer than its column is refused, other names included.
     */
    @Test
    void refusesTooLongNames() {
        String firstName = NAME_LETTER.repeat(MAX_FIRST_NAME_LENGTH + 1);
        String lastName = NAME_LETTER.repeat(MAX_LAST_NAME_LENGTH + 1);
        String otherNames = NAME_LETTER.repeat(MAX_OTHER_NAMES_LENGTH + 1);

        assertValidationFailure(() -> new UserIdentity(firstName, LAST_NAME, null, EMAIL),
                String.format(MSG_MAX_LENGTH, FIELD_FIRST_NAME, MAX_FIRST_NAME_LENGTH, firstName.length()));
        assertValidationFailure(() -> new UserIdentity(FIRST_NAME, lastName, null, EMAIL),
                String.format(MSG_MAX_LENGTH, FIELD_LAST_NAME, MAX_LAST_NAME_LENGTH, lastName.length()));
        assertValidationFailure(() -> new UserIdentity(FIRST_NAME, LAST_NAME, otherNames, EMAIL),
                String.format(MSG_MAX_LENGTH, FIELD_OTHER_NAMES, MAX_OTHER_NAMES_LENGTH, otherNames.length()));
    }

    /**
     * Verifies an identity with and without other names keeps every part.
     */
    @Test
    void keepsEveryPart() {
        assertThat(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL).otherNames()).isEqualTo(OTHER_NAMES);
        assertThat(new UserIdentity(FIRST_NAME, LAST_NAME, null, EMAIL).otherNames()).isNull();
    }

    /**
     * Verifies {@code trimmed} trims the names and turns blank other names into {@code null}, keeping the email.
     */
    @Test
    void trimsNames() {
        assertThat(UserIdentity.trimmed(String.format(PADDED_FORMAT, FIRST_NAME),
                String.format(PADDED_FORMAT, LAST_NAME), String.format(PADDED_FORMAT, OTHER_NAMES), EMAIL))
                .isEqualTo(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL));
        assertThat(UserIdentity.trimmed(FIRST_NAME, LAST_NAME, BLANK, EMAIL).otherNames()).isNull();
        assertThat(UserIdentity.trimmed(FIRST_NAME, LAST_NAME, null, EMAIL).otherNames()).isNull();
    }

    /**
     * Verifies {@code toString} shows only the masked email, never a name or the address itself.
     */
    @Test
    void toStringMasksEmailAndHidesNames() {
        assertThat(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL).toString())
                .isEqualTo(String.format(USER_IDENTITY_TO_STRING_FORMAT, Emails.mask(EMAIL)))
                .doesNotContain(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL);
    }
}
