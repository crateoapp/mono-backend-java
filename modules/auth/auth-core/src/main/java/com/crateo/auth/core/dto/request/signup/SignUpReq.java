package com.crateo.auth.core.dto.request.signup;

import static com.crateo.auth.core.constant.password.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.password.PasswordConstants.MSG_NEW_PASSWORD_RULE;
import static com.crateo.auth.core.constant.password.PasswordConstants.NEW_PASSWORD_REGEX;
import static com.crateo.auth.core.constant.signup.SignUpConstants.SIGN_UP_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_LAST_NAME_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_OTHER_NAMES_LENGTH;
import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_NAME_REGEX;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;

import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /sign-up}. The business name follows CustomerModule's rule (at least two words), so the saga's
 * call to create the business can't be refused for it later. Name lengths are checked as sent, before trimming. The
 * email's format is checked after it is trimmed, by {@code Emails.normalize}, as for sign-in.
 *
 * @param businessName the business name
 * @param firstName    the owner's first name
 * @param lastName     the owner's last name
 * @param otherNames   the owner's middle names, if any
 * @param email        the address as typed
 * @param password     at least {@code MIN_PASSWORD_LENGTH} characters, with an uppercase letter and a digit
 */
public record SignUpReq(
        @NotBlank @Size(max = MAX_BUSINESS_NAME_LENGTH) @Pattern(regexp = BUSINESS_NAME_REGEX) String businessName,
        @NotBlank @Size(max = MAX_FIRST_NAME_LENGTH) String firstName,
        @NotBlank @Size(max = MAX_LAST_NAME_LENGTH) String lastName,
        @Nullable @Size(max = MAX_OTHER_NAMES_LENGTH) String otherNames,
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) String email,
        @NotBlank @Size(min = MIN_PASSWORD_LENGTH, max = MAX_PASSWORD_LENGTH)
        @Pattern(regexp = NEW_PASSWORD_REGEX, message = MSG_NEW_PASSWORD_RULE) String password
) {

    /**
     * Describes the request with the email masked by {@code Emails.mask}, and without the names and password, so none
     * of them reaches a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(SIGN_UP_REQUEST_TO_STRING_FORMAT, Emails.mask(email));
    }
}
