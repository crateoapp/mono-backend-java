package com.crateo.auth.core.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The tokens of a signed-in session in one business.
 *
 * @param businessId the business the access token is for
 * @param access     the RS256 access token
 * @param refresh    the opaque refresh token
 */
public record IssuedTokens(@NotNull UUID businessId, @NotNull @Valid IssuedToken access,
                           @NotNull @Valid IssuedToken refresh) {
}
