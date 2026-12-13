package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_INSPECTION_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.util.Emails;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteInspection}: the checks its constructor makes and the {@code toString} that masks the
 * email.
 */
class InviteInspectionTest {

    private static final String BLANK = " ";

    /**
     * Verifies a missing expiry, or a blank business name or email, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new InviteInspection(null, BUSINESS_NAME, EMAIL, true),
                String.format(MSG_REQUIRED, FIELD_EXPIRES_AT));
        assertValidationFailure(() -> new InviteInspection(NOW, BLANK, EMAIL, true),
                String.format(MSG_BLANK, FIELD_BUSINESS_NAME));
        assertValidationFailure(() -> new InviteInspection(NOW, BUSINESS_NAME, BLANK, true),
                String.format(MSG_BLANK, FIELD_EMAIL));
    }

    /**
     * Verifies {@code toString} masks the email and leaves out the business name.
     */
    @Test
    void toStringMasksEmail() {
        InviteInspection inspection = new InviteInspection(NOW, BUSINESS_NAME, EMAIL, true);

        assertThat(inspection.toString())
                .isEqualTo(String.format(INVITE_INSPECTION_TO_STRING_FORMAT, NOW, Emails.mask(EMAIL), true))
                .doesNotContain(EMAIL, BUSINESS_NAME);
    }
}
