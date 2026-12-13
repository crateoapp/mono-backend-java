package com.crateo.auth.core.model.session;

import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * The tokens of a signed-in session in one business.
 *
 * @param tenantId the business the access token is for
 * @param access   the RS256 access token
 * @param refresh  the opaque refresh token
 */
public record IssuedTokens(@NotNull TenantId tenantId, @NotNull @Valid IssuedToken access,
                           @NotNull @Valid IssuedToken refresh) {
}
