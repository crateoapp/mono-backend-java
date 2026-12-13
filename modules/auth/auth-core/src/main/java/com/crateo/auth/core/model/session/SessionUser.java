package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.constant.user.UserConstants.SESSION_USER_TO_STRING_FORMAT;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;

import com.crateo.auth.core.model.user.UserIdentity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/**
 * What a new access token reads of its user: the authorization version and the identity it carries as claims. Built
 * by the query of {@code AppUserRepo.findSessionUserById}.
 *
 * @param authVersion the user's authorization version ({@code av})
 * @param firstName   the first name
 * @param lastName    the last name
 * @param otherNames  the middle names, if any
 * @param email       the normalised email
 */
public record SessionUser(
        @Min(MIN_AUTH_VERSION) long authVersion,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @Nullable String otherNames,
        @NotBlank String email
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
     * Describes the user by authorization version only, so logging it leaks no personal data.
     *
     * @return the log-safe description
     */
    @Override
    public String toString() {
        return String.format(SESSION_USER_TO_STRING_FORMAT, authVersion);
    }
}
