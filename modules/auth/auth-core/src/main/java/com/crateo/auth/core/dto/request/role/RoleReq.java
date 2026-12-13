package com.crateo.auth.core.dto.request.role;

import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;

import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One entry of a role set ({@code InviteReq.roles}, {@code MemberRolesReq.roles}): a role at a location, or at every
 * location for {@code OWNER} and {@code ACCOUNTANT}, which take no location.
 *
 * @param locationId the location; omitted for {@code OWNER} and {@code ACCOUNTANT}
 * @param role       the role given there
 */
public record RoleReq(@Nullable UUID locationId, @NotNull Role role) {

    /**
     * Returns the location as stored: {@code locationId}, or {@code UserConstants.ALL_LOCATIONS_ID} when omitted.
     *
     * @return the stored location
     */
    public UUID storedLocationId() {
        return Objects.requireNonNullElse(locationId, ALL_LOCATIONS_ID);
    }
}
