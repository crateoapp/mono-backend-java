package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITED_BY;
import static com.crateo.auth.core.constant.invite.InviteConstants.NEW_INVITE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.role.RoleConstants.FIELD_ROLES;
import static com.crateo.auth.core.constant.role.RoleConstants.MAX_ROLE_ENTRIES;
import static com.crateo.auth.core.constant.role.RoleConstants.MIN_ROLE_ENTRIES;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITER_NAME;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;

import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * An invite to check and send: the invitee's email and roles, and who sent it from where.
 *
 * @param email       the invitee's address, normalised by {@code Emails.normalize}
 * @param roles       the roles to give; kept as an unmodifiable copy
 * @param clientIp    the inviter's IP address, for the audit log
 * @param invitedBy   the inviting user
 * @param inviterName the inviting user's first name, for the email
 * @param businessId  the inviting user's business
 */
public record NewInvite(
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) String email,
        @NotEmpty @Size(max = MAX_ROLE_ENTRIES) List<@NotNull @Valid RoleReq> roles,
        @NotBlank String clientIp,
        @NotNull UUID invitedBy,
        @NotBlank @Size(max = MAX_FIRST_NAME_LENGTH) String inviterName,
        @NotNull UUID businessId
) {

    /**
     * Normalises {@code email} with {@code Emails.normalize}, checks every other part, then keeps an unmodifiable copy
     * of {@code roles}. Bean Validation only runs when the record reaches a {@code @Validated} method, so these checks
     * make sure no invalid {@code NewInvite} exists before then.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank, {@code email} or
     *                                                             {@code inviterName} is too long, {@code email} is
     *                                                             not shaped like an email address, or
     *                                                             {@code roles} holds fewer than one or more than
     *                                                             {@code MAX_ROLE_ENTRIES}
     * @throws NullPointerException when {@code roles} holds a null entry
     */
    public NewInvite {
        email = Emails.normalize(email);
        Guards.requireNonNull(roles, FIELD_ROLES);
        Guards.requireBetween(roles.size(), MIN_ROLE_ENTRIES, MAX_ROLE_ENTRIES, FIELD_ROLES);
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        Guards.requireNonNull(invitedBy, FIELD_INVITED_BY);
        Guards.requireNotBlank(inviterName, FIELD_INVITER_NAME);
        Guards.requireMaxLength(inviterName, MAX_FIRST_NAME_LENGTH, FIELD_INVITER_NAME);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        roles = List.copyOf(roles);
    }

    /**
     * Describes the invite with the email masked by {@code Emails.mask}, and without the client IP.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(NEW_INVITE_TO_STRING_FORMAT, Emails.mask(email), roles, invitedBy, businessId);
    }
}
