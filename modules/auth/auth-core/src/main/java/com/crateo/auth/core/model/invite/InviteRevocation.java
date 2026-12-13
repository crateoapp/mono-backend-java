package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_REVOKED_BY;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_REVOCATION_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITE_ID;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A request to withdraw a pending invite.
 *
 * @param inviteId   the invite
 * @param revokedBy  the user withdrawing it
 * @param businessId the user's business, which must own the invite
 * @param clientIp   the user's IP address, for the audit log
 */
public record InviteRevocation(
        @NotNull UUID inviteId,
        @NotNull UUID revokedBy,
        @NotNull UUID businessId,
        @NotBlank String clientIp
) {

    /**
     * Checks every part. Bean Validation doesn't run when a record is built, so these checks make sure no invalid
     * {@code InviteRevocation} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank
     */
    public InviteRevocation {
        Guards.requireNonNull(inviteId, FIELD_INVITE_ID);
        Guards.requireNonNull(revokedBy, FIELD_REVOKED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
    }

    /**
     * Describes the revocation without the client IP.
     *
     * @return the log-safe description
     */
    @Override
    public String toString() {
        return String.format(INVITE_REVOCATION_TO_STRING_FORMAT, inviteId, revokedBy, businessId);
    }
}
