package com.crateo.auth.core.dto.request.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.ACCEPT_INVITE_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.password.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.password.PasswordConstants.MSG_NEW_PASSWORD_RULE;
import static com.crateo.auth.core.constant.password.PasswordConstants.NEW_PASSWORD_REGEX;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_LAST_NAME_LENGTH;
import static com.crateo.auth.core.constant.user.UserConstants.MAX_OTHER_NAMES_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /invites/accept}. The names and password are needed only when the email has no verified account.
 *
 * @param token      the token from the link
 * @param firstName  the new user's first name
 * @param lastName   the new user's last name
 * @param otherNames the new user's middle names, if any
 * @param password   the new user's password: at least {@code MIN_PASSWORD_LENGTH} characters, with an uppercase letter
 *                   and a digit
 */
public record AcceptInviteReq(
        @NotBlank @Size(max = MAX_TOKEN_LENGTH) String token,
        @Nullable @Size(max = MAX_FIRST_NAME_LENGTH) String firstName,
        @Nullable @Size(max = MAX_LAST_NAME_LENGTH) String lastName,
        @Nullable @Size(max = MAX_OTHER_NAMES_LENGTH) String otherNames,
        @Nullable @Size(min = MIN_PASSWORD_LENGTH, max = MAX_PASSWORD_LENGTH)
        @Pattern(regexp = NEW_PASSWORD_REGEX, message = MSG_NEW_PASSWORD_RULE) String password
) {

    /**
     * Describes the request without the token, the names or the password.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return ACCEPT_INVITE_REQUEST_TO_STRING;
    }
}
