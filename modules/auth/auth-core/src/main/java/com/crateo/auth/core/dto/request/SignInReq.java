package com.crateo.auth.core.dto.request;

import static com.crateo.auth.core.constant.AuthWebConstants.SIGN_IN_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.auth.core.constant.UserConstants.MAX_EMAIL_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /sign-in}. The email's format is checked after it is trimmed, by {@code Emails.normalize}, so
 * a stray space from a phone keyboard is not refused here.
 *
 * @param email    the address as typed
 * @param password the password
 */
public record SignInReq(
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) String email,
        @NotBlank @Size(max = MAX_PASSWORD_LENGTH) String password
) {

    /**
     * Describes the request without its email or password, so neither reaches a log.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return SIGN_IN_REQUEST_TO_STRING;
    }
}
