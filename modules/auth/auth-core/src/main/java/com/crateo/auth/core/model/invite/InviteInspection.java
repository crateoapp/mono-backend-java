package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_INSPECTION_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;

import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * What the accept page shows for a pending invite.
 *
 * @param expiresAt     when the link stops working
 * @param businessName  the business the invitee is asked to join
 * @param email         the invitee's normalised address
 * @param accountExists whether the email has a verified account; an unverified one counts as none
 */
public record InviteInspection(
        @NotNull Instant expiresAt,
        @NotBlank String businessName,
        @NotBlank String email,
        boolean accountExists
) {

    /**
     * Checks every part. Bean Validation doesn't run when a record is built, so these checks make sure no invalid
     * {@code InviteInspection} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank
     */
    public InviteInspection {
        Guards.requireNonNull(expiresAt, FIELD_EXPIRES_AT);
        Guards.requireNotBlank(businessName, FIELD_BUSINESS_NAME);
        Guards.requireNotBlank(email, FIELD_EMAIL);
    }

    /**
     * Describes the inspection with the email masked by {@code Emails.mask}, and without the business name.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(INVITE_INSPECTION_TO_STRING_FORMAT, expiresAt, Emails.mask(email), accountExists);
    }
}
