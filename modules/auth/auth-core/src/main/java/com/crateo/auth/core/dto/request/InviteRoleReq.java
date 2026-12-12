package com.crateo.auth.core.dto.request;

import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One entry of {@code InviteReq.roles}: a role at a location, or at every location for {@code OWNER} and
 * {@code ACCOUNTANT}, which take no location.
 *
 * @param locationId the location; omitted for {@code OWNER} and {@code ACCOUNTANT}
 * @param role       the role given there
 */
public record InviteRoleReq(@Nullable UUID locationId, @NotNull Role role) {
}
