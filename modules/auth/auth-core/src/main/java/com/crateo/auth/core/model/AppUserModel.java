package com.crateo.auth.core.model;

import static com.crateo.auth.core.constant.UserConstants.APP_USER_MODEL_TO_STRING_FORMAT;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * What sign-in reads of a user: the ID, the password hash and the authorization version. Built by the query of
 * {@code AppUserRepo.findByEmail}, so the user is never loaded as a managed {@code AppUser} entity. Read-only: a
 * change to the user goes through the entity or an update query.
 *
 * @param id           the user
 * @param passwordHash the stored Argon2id hash
 * @param authVersion  the user's authorization version ({@code av})
 */
public record AppUserModel(
        @NotNull UUID id,
        @NotBlank String passwordHash,
        @Min(MIN_AUTH_VERSION) long authVersion
) {

    /**
     * Returns the model without {@code passwordHash}, so logging it never leaks the hash.
     *
     * @return the ID and authorization version, with the hash masked
     */
    @Override
    public String toString() {
        return String.format(APP_USER_MODEL_TO_STRING_FORMAT, id, authVersion);
    }
}
