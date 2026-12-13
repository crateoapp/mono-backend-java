package com.crateo.auth.core.model.password;

import static com.crateo.auth.core.constant.password.PasswordResetConstants.PASSWORD_CHANGE_TO_STRING_FORMAT;
import static com.crateo.platform.security.SecurityConstants.MIN_AUTH_VERSION;

import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * What a password change leaves for the steps after its commit: the user's email, whose sign-in failures are then
 * forgotten, and the new authorization version, which Redis then holds so the user's older access tokens are refused.
 * Built by the query of {@code AppUserRepo.findPasswordChangeById}.
 *
 * @param email       the user's normalised address
 * @param authVersion the authorization version after the change
 */
public record PasswordChange(@NotBlank String email, @Min(MIN_AUTH_VERSION) long authVersion) {

    /**
     * Describes the change with the email masked by {@code Emails.mask}, so it never reaches a log in full.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(PASSWORD_CHANGE_TO_STRING_FORMAT, Emails.mask(email), authVersion);
    }
}
