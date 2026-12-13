package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.FIELD_INVITE;
import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_ACCEPTANCE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;

import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * A checked invite accept, ready to write.
 *
 * @param clientIp     the caller's IP address, for the audit log
 * @param invite       the pending invite
 * @param user         the account of the invite's email, or {@code null} when it has none
 * @param accountSetup the names and password hash; set whenever {@code user} is {@code null} or unverified
 */
public record InviteAcceptance(
        @NotBlank String clientIp,
        @NotNull @Valid PendingInvite invite,
        @Nullable AppUserModel user,
        @Nullable @Valid AccountSetup accountSetup
) {

    /**
     * Checks the client IP and the invite. Bean Validation doesn't run when a record is built, so these checks make
     * sure no invalid {@code InviteAcceptance} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code clientIp} is blank or {@code invite} null
     */
    public InviteAcceptance {
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        Guards.requireNonNull(invite, FIELD_INVITE);
    }

    /**
     * Returns this accept against the account {@code found}.
     *
     * @param found the account
     * @return a copy with {@code user} set to {@code found}
     */
    public InviteAcceptance withUser(AppUserModel found) {
        return new InviteAcceptance(clientIp, invite, found, accountSetup);
    }

    /**
     * Describes the accept without the client IP.
     *
     * @return the log-safe description
     */
    @Override
    public String toString() {
        return String.format(INVITE_ACCEPTANCE_TO_STRING_FORMAT, invite, user, accountSetup);
    }
}
