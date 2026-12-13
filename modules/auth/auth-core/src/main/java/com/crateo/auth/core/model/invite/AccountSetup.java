package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.ACCOUNT_SETUP_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_PASSWORD_HASH;

import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * The names and password hash for an invitee's new or unverified account.
 *
 * @param identity     the names and the invite's email
 * @param passwordHash the hash from {@code PasswordEncoderService.hash}, never the password itself
 */
public record AccountSetup(@NotNull @Valid UserIdentity identity, @NotBlank String passwordHash) {

    /**
     * Checks every part. Bean Validation doesn't run when a record is built, so these checks make sure no invalid
     * {@code AccountSetup} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank
     */
    public AccountSetup {
        Guards.requireNonNull(identity, FIELD_IDENTITY);
        Guards.requireNotBlank(passwordHash, FIELD_PASSWORD_HASH);
    }

    /**
     * Describes the setup by its masked identity, without the password hash.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(ACCOUNT_SETUP_TO_STRING_FORMAT, identity);
    }
}
