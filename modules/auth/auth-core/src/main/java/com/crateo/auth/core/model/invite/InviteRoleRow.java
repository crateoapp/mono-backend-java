package com.crateo.auth.core.model.invite;

import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One role an invite grants, with its invite. Built by the query of
 * {@code InvitationRoleRepo.findByInvitations}, which reads the role column as stored, so it arrives as the
 * {@code Role} name.
 *
 * @param invitationId the invite
 * @param locationId   the location, or {@code UserConstants.ALL_LOCATIONS_ID} for every location
 * @param roleName     the {@code Role} name granted there
 */
public record InviteRoleRow(@NotNull UUID invitationId, @NotNull UUID locationId, @NotBlank String roleName) {

    /**
     * Returns the role granted at the location.
     *
     * @return {@code roleName} as a {@code Role}
     * @throws IllegalArgumentException when {@code roleName} names no {@code Role}, which means a corrupt row
     */
    public Role role() {
        return Role.valueOf(roleName);
    }
}
