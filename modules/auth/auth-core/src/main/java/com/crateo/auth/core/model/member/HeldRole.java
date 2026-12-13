package com.crateo.auth.core.model.member;

import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One role a member holds, with their membership. Built by the queries of {@code MembershipRoleRepo.findHeld} and
 * {@code findByMemberships}, which read the role column as stored, so it arrives as the {@code Role} name.
 *
 * @param membershipId the member's membership
 * @param locationId   the location, or {@code UserConstants.ALL_LOCATIONS_ID} for every location
 * @param roleName     the {@code Role} name held there
 */
public record HeldRole(@NotNull UUID membershipId, @NotNull UUID locationId, @NotBlank String roleName) {

    /**
     * Returns the role held at the location.
     *
     * @return {@code roleName} as a {@code Role}
     * @throws IllegalArgumentException when {@code roleName} names no {@code Role}, which means a corrupt row
     */
    public Role role() {
        return Role.valueOf(roleName);
    }
}
