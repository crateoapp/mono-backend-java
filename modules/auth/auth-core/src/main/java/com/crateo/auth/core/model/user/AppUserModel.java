package com.crateo.auth.core.model.user;

import static com.crateo.auth.core.constant.user.UserConstants.APP_USER_MODEL_TO_STRING_FORMAT;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What sign-in and the verification resend read of a user: the ID, the password hash, the authorization version, the
 * identity an access token carries, and when the email was verified. Built by the query of
 * {@code AppUserRepo.findByEmail}, so the user is never loaded as a managed {@code AppUser} entity. Read-only: a
 * change to the user goes through the entity or an update query.
 *
 * @param id              the user
 * @param passwordHash    the stored Argon2id hash
 * @param authVersion     the user's authorization version ({@code av})
 * @param firstName       the user's first name, which the verification email greets
 * @param lastName        the user's last name
 * @param otherNames      the user's middle names, if any
 * @param email           the user's normalised email
 * @param emailVerifiedAt when the email was verified; {@code null} while it is not
 */
public record AppUserModel(
        @NotNull UUID id,
        @NotBlank String passwordHash,
        @Min(MIN_AUTH_VERSION) long authVersion,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @Nullable String otherNames,
        @NotBlank String email,
        @Nullable Instant emailVerifiedAt
) {

    /**
     * Returns the user's names and email as a checked {@code UserIdentity}.
     *
     * @return the identity
     */
    public UserIdentity identity() {
        return new UserIdentity(firstName, lastName, otherNames, email);
    }

    /**
     * Tells whether the user has verified their email, which sign-in requires.
     *
     * @return {@code true} when {@code emailVerifiedAt} is set
     */
    public boolean emailVerified() {
        return Objects.nonNull(emailVerifiedAt);
    }

    /**
     * Returns the model without {@code passwordHash}, the names or the email, so logging it never leaks the hash or
     * personal data.
     *
     * @return the ID and authorization version, with the hash masked
     */
    @Override
    public String toString() {
        return String.format(APP_USER_MODEL_TO_STRING_FORMAT, id, authVersion);
    }
}
