package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_ROW_TO_STRING_FORMAT;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/**
 * One invite on a page of the business's invites, with who sent it. Built by the query of
 * {@code InvitationRepo.findPage}, which reads the status column as stored, so it arrives as the
 * {@code InvitationStatus} name.
 *
 * @param inviteId         the invite, the page's sort key
 * @param email            the invitee's normalised address
 * @param statusName       the {@code InvitationStatus} name
 * @param invitedBy        the user who sent it
 * @param inviterFirstName the sender's first name
 * @param inviterLastName  the sender's last name
 * @param sentAt           when the invite was created
 */
public record InviteRow(
        @NotNull UUID inviteId,
        @NotBlank String email,
        @NotBlank String statusName,
        @NotNull UUID invitedBy,
        @NotBlank String inviterFirstName,
        @NotBlank String inviterLastName,
        @NotNull Instant sentAt
) {

    /**
     * Returns where the invite stands.
     *
     * @return {@code statusName} as an {@code InvitationStatus}
     * @throws IllegalArgumentException when {@code statusName} names no {@code InvitationStatus}, which means a
     *                                  corrupt row
     */
    public InvitationStatus status() {
        return InvitationStatus.valueOf(statusName);
    }

    /**
     * Describes the invite with the email masked by {@code Emails.mask} and without the sender's names.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(INVITE_ROW_TO_STRING_FORMAT, inviteId, Emails.mask(email), statusName, invitedBy,
                sentAt);
    }
}
