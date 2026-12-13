package com.crateo.auth.core.model.user;

import static com.crateo.auth.core.constant.user.UserConstants.FIELD_OTHER_NAMES;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_LAST_NAME_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_OTHER_NAMES_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.USER_IDENTITY_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_FIRST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_LAST_NAME;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;

import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * Who a user is, as stored on {@code app_user}: names trimmed and the email normalised by {@code Emails.normalize}.
 * The first name's limit is {@code MAX_FIRST_NAME_LENGTH}, the one VerificationModule's emails accept, so every stored
 * first name can greet the user.
 *
 * @param firstName  the first name, trimmed
 * @param lastName   the last name, trimmed
 * @param otherNames middle names, trimmed; {@code null} when none were given
 * @param email      the normalised address
 */
public record UserIdentity(
        @NotBlank @Size(max = MAX_FIRST_NAME_LENGTH) String firstName,
        @NotBlank @Size(max = MAX_LAST_NAME_LENGTH) String lastName,
        @Nullable @Size(max = MAX_OTHER_NAMES_LENGTH) String otherNames,
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) @Pattern(regexp = EMAIL_REGEX) String email
) {

    /**
     * Checks every part. Bean Validation doesn't run when a record is built, so these checks make sure no invalid
     * {@code UserIdentity} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a name or
     *                                                             the email is blank, too long or misshapen
     */
    public UserIdentity {
        Guards.requireNotBlank(firstName, FIELD_FIRST_NAME);
        Guards.requireMaxLength(firstName, MAX_FIRST_NAME_LENGTH, FIELD_FIRST_NAME);
        Guards.requireNotBlank(lastName, FIELD_LAST_NAME);
        Guards.requireMaxLength(lastName, MAX_LAST_NAME_LENGTH, FIELD_LAST_NAME);
        if (Objects.nonNull(otherNames)) {
            Guards.requireMaxLength(otherNames, MAX_OTHER_NAMES_LENGTH, FIELD_OTHER_NAMES);
        }
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireMaxLength(email, MAX_EMAIL_LENGTH, FIELD_EMAIL);
        Guards.requireMatches(email, EMAIL_PATTERN, FIELD_EMAIL);
    }

    /**
     * Builds an identity from names as a user typed them: each trimmed, and blank {@code otherNames} stored as none.
     *
     * @param firstName  the first name as sent
     * @param lastName   the last name as sent
     * @param otherNames the middle names as sent, if any
     * @param email      the address, already normalised by {@code Emails.normalize}
     * @return the identity
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when a name or
     *                                                             the email is blank, too long or misshapen
     */
    public static UserIdentity trimmed(String firstName, String lastName, @Nullable String otherNames, String email) {
        return new UserIdentity(firstName.trim(), lastName.trim(), StringUtils.trimToNull(otherNames), email);
    }

    /**
     * Describes the identity with the email masked by {@code Emails.mask} and the names left out, so no personal data
     * reaches a log.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return String.format(USER_IDENTITY_TO_STRING_FORMAT, Emails.mask(email));
    }
}
