package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.PENDING_INVITE_TO_STRING_FORMAT;

import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * An invite still waiting to be accepted, built by {@code InvitationRepo.findPending}.
 *
 * @param inviteId   the invite
 * @param businessId the business it invites to
 * @param email      the invitee's normalised address
 */
public record PendingInvite(@NotNull UUID inviteId, @NotNull UUID businessId, @NotBlank String email) {

    /**
     * Describes the invite with the email masked by {@code Emails.mask}.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(PENDING_INVITE_TO_STRING_FORMAT, inviteId, businessId, Emails.mask(email));
    }
}
