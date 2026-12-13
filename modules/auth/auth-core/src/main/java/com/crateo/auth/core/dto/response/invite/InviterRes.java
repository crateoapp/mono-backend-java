package com.crateo.auth.core.dto.response.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INVITER_RESPONSE_TO_STRING_FORMAT;

import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * Who sent an invite, in {@code InviteSummaryRes}.
 *
 * @param userId    the sender
 * @param firstName the sender's first name
 * @param lastName  the sender's last name
 */
public record InviterRes(@NonNull UUID userId, @NonNull String firstName, @NonNull String lastName) {

    /**
     * Describes the sender without the names.
     *
     * @return the log-safe description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(INVITER_RESPONSE_TO_STRING_FORMAT, userId);
    }
}
