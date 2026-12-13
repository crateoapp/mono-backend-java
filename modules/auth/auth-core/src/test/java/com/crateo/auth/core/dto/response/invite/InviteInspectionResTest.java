package com.crateo.auth.core.dto.response.invite;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_INSPECTION_RESPONSE_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.model.invite.InviteInspection;
import com.crateo.auth.core.util.Emails;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteInspectionRes}: {@code valid} copies the inspection, {@code invalid} carries nothing,
 * and {@code toString} masks the email.
 */
class InviteInspectionResTest {

    /**
     * Verifies {@code valid} copies every part of the inspection.
     */
    @Test
    void validCopiesInspection() {
        InviteInspectionRes response = InviteInspectionRes.valid(new InviteInspection(NOW, BUSINESS_NAME, EMAIL, true));

        assertThat(response).isEqualTo(new InviteInspectionRes(true, NOW, BUSINESS_NAME, EMAIL, true));
    }

    /**
     * Verifies {@code invalid} says the link is invalid and carries no details.
     */
    @Test
    void invalidCarriesNothing() {
        assertThat(InviteInspectionRes.invalid()).isEqualTo(new InviteInspectionRes(false, null, null, null, null));
    }

    /**
     * Verifies {@code toString} masks the email and leaves out the business name.
     */
    @Test
    void toStringMasksEmail() {
        InviteInspectionRes response = new InviteInspectionRes(true, NOW, BUSINESS_NAME, EMAIL, true);

        assertThat(response.toString())
                .isEqualTo(String.format(INVITE_INSPECTION_RESPONSE_TO_STRING_FORMAT, true, NOW, Emails.mask(EMAIL),
                        true))
                .doesNotContain(EMAIL, BUSINESS_NAME);
    }
}
