package com.crateo.auth.core.model.signup;

import static com.crateo.auth.core.constant.signup.SignUpConstants.NEW_SIGN_UP_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;

import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * What a sign-up writes before its saga starts: the business name, the owner's identity and their password hash.
 *
 * @param businessName the business name, trimmed
 * @param identity     the owner's names and normalised email
 * @param passwordHash the hash from {@code PasswordEncoderService.hash}, never the password itself
 */
public record NewSignUp(
        @NotBlank @Size(max = MAX_BUSINESS_NAME_LENGTH) String businessName,
        @NotNull @Valid UserIdentity identity,
        @NotBlank String passwordHash
) {

    /**
     * Checks every part. Bean Validation doesn't run when a record is built, so these checks make sure no invalid
     * {@code NewSignUp} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a part
     *                                                             is null or blank, or the name is too long
     */
    public NewSignUp {
        Guards.requireNotBlank(businessName, FIELD_BUSINESS_NAME);
        Guards.requireMaxLength(businessName, MAX_BUSINESS_NAME_LENGTH, FIELD_BUSINESS_NAME);
        Guards.requireNonNull(identity, FIELD_IDENTITY);
        Guards.requireNotBlank(passwordHash, FIELD_PASSWORD_HASH);
    }

    /**
     * Describes the sign-up by its masked identity, without the business name or the password hash.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(NEW_SIGN_UP_TO_STRING_FORMAT, identity);
    }
}
