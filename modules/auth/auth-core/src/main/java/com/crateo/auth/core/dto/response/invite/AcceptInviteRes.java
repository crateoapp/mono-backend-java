package com.crateo.auth.core.dto.response.invite;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Body of {@code POST /invites/accept}.
 *
 * @param businessId the business the user joined
 */
public record AcceptInviteRes(@NotNull UUID businessId) {
}
