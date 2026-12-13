package com.crateo.auth.core.dto.request.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.role.RoleConstants.MAX_ROLE_ENTRIES;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.util.Emails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * Body of {@code POST /invites}. The email's format is checked after it is trimmed, by {@code Emails.normalize}, as
 * for sign-in; the role rules are checked by {@code InviteService}.
 *
 * @param email the invitee's address as typed
 * @param roles the roles to give, at most {@code MAX_ROLE_ENTRIES}
 */
public record InviteReq(
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) String email,
        @NotEmpty @Size(max = MAX_ROLE_ENTRIES) List<@NotNull @Valid RoleReq> roles
) {

    /**
     * Describes the request with the email masked by {@code Emails.mask}, so it never reaches a log in full.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(INVITE_REQUEST_TO_STRING_FORMAT, Emails.mask(email), roles);
    }
}
