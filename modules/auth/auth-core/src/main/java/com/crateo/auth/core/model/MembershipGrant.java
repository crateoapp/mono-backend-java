package com.crateo.auth.core.model;

import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * One row of a user's access: the role a membership holds at one location. Built by the {@code QUERY_GRANTS} query,
 * which reads the role column as stored, so it arrives as the {@code Role} name.
 *
 * @param businessId the membership's business
 * @param locationId the location, or {@code UserConstants.ALL_LOCATIONS_ID} for every location
 * @param roleName   the {@code Role} name held there
 */
public record MembershipGrant(
        @NotNull UUID businessId,
        @NotNull UUID locationId,
        @NotBlank String roleName
) {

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
