package com.crateo.auth.core.dto.response.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT;

import com.crateo.auth.core.dto.response.role.RoleRes;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.invite.InviteRow;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.auth.core.util.Emails;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * One item of {@code GET /invites}. A pending invite's link expires a fixed time after {@code sentAt}, but the invite
 * stays pending until it is accepted, replaced or revoked.
 *
 * @param inviteId  the invite
 * @param email     the invited address
 * @param status    where the invite stands
 * @param invitedBy who sent it
 * @param sentAt    when it was sent
 * @param roles     the roles it grants
 */
public record InviteSummaryRes(
        @NonNull UUID inviteId,
        @NonNull String email,
        @NonNull InvitationStatus status,
        @NonNull InviterRes invitedBy,
        @NonNull Instant sentAt,
        @NonNull List<RoleRes> roles
) {

    /**
     * Returns the item for {@code listed}.
     *
     * @param listed the invite and its roles
     * @return the item
     */
    public static @NonNull InviteSummaryRes from(@NonNull ListedInvite listed) {
        InviteRow invite = listed.invite();
        InviterRes inviter = new InviterRes(invite.invitedBy(), invite.inviterFirstName(), invite.inviterLastName());
        List<RoleRes> roles = listed.roles().stream()
                .map(role -> RoleRes.of(role.locationId(), role.role()))
                .toList();
        return new InviteSummaryRes(invite.inviteId(), invite.email(), invite.status(), inviter, invite.sentAt(),
                roles);
    }

    /**
     * Describes the invite with the email masked by {@code Emails.mask} and without the sender's names.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(INVITE_SUMMARY_RESPONSE_TO_STRING_FORMAT, inviteId, Emails.mask(email), status,
                invitedBy, sentAt, roles);
    }
}
