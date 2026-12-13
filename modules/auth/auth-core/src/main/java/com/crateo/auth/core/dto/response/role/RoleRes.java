package com.crateo.auth.core.dto.response.role;

import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;

import com.crateo.platform.contracts.security.Role;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One role a member holds or an invite grants, shaped like {@code RoleReq}: a role at a location, or at every location
 * for {@code OWNER} and {@code ACCOUNTANT}, which have no location.
 *
 * @param locationId the location; {@code null} for every location
 * @param role       the role there
 */
public record RoleRes(@Nullable UUID locationId, @NonNull Role role) {

    /**
     * Returns the role as a client sees it, turning {@code UserConstants.ALL_LOCATIONS_ID} back into no location.
     *
     * @param storedLocationId the location as stored
     * @param role             the role there
     * @return the role
     */
    public static @NonNull RoleRes of(@NonNull UUID storedLocationId, @NonNull Role role) {
        return new RoleRes(ALL_LOCATIONS_ID.equals(storedLocationId) ? null : storedLocationId, role);
    }
}
