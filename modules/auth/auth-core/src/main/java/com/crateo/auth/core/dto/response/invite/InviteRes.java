package com.crateo.auth.core.dto.response.invite;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Body of {@code POST /invites}. The link is emailed in the background, so the answer only names the invite.
 *
 * @param inviteId the new invite
 */
public record InviteRes(@NotNull UUID inviteId) {
}
