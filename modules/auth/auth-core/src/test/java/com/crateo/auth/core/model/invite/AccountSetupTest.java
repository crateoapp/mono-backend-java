package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.invite.InviteConstants.ACCOUNT_SETUP_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code AccountSetup}: the checks its constructor makes and the {@code toString} that hides the hash.
 */
class AccountSetupTest {

    private static final String BLANK = " ";

    /**
     * Verifies a missing identity or a blank password hash is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new AccountSetup(null, PASSWORD_HASH),
                String.format(MSG_REQUIRED, FIELD_IDENTITY));
        assertValidationFailure(() -> new AccountSetup(identity(), BLANK),
                String.format(MSG_BLANK, FIELD_PASSWORD_HASH));
    }

    /**
     * Verifies {@code toString} shows the masked identity and never the hash.
     */
    @Test
    void toStringHidesHash() {
        AccountSetup accountSetup = new AccountSetup(identity(), PASSWORD_HASH);

        assertThat(accountSetup.toString())
                .isEqualTo(String.format(ACCOUNT_SETUP_TO_STRING_FORMAT, identity()))
                .doesNotContain(PASSWORD_HASH);
    }
}
