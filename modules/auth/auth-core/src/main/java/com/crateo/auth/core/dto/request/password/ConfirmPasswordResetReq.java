package com.crateo.auth.core.dto.request.password;

import static com.crateo.auth.core.constant.password.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.password.PasswordConstants.MIN_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.password.PasswordConstants.MSG_NEW_PASSWORD_RULE;
import static com.crateo.auth.core.constant.password.PasswordConstants.NEW_PASSWORD_REGEX;
import static com.crateo.auth.core.constant.password.PasswordResetConstants.CONFIRM_PASSWORD_RESET_REQUEST_TO_STRING;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Body of {@code POST /password/reset/confirm}: the token from the reset link, which the web app's page reads from the
 * link and posts, so the token never sits in this API's access logs, and the new password, under the same rule as at
 * sign-up.
 *
 * @param token       the token from the link
 * @param newPassword at least {@code MIN_PASSWORD_LENGTH} characters, with an uppercase letter and a digit
 */
public record ConfirmPasswordResetReq(
        @NotBlank @Size(max = MAX_TOKEN_LENGTH) String token,
        @NotBlank @Size(min = MIN_PASSWORD_LENGTH, max = MAX_PASSWORD_LENGTH)
        @Pattern(regexp = NEW_PASSWORD_REGEX, message = MSG_NEW_PASSWORD_RULE) String newPassword
) {

    /**
     * Describes the request without the token or the password, so neither reaches a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return CONFIRM_PASSWORD_RESET_REQUEST_TO_STRING;
    }
}
