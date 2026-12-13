package com.crateo.auth.core.dto.request.password;

import static com.crateo.auth.core.constant.password.PasswordResetConstants.PASSWORD_RESET_REQUEST_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Body of {@code POST /password/reset}. The email's format is checked after it is trimmed, by
 * {@code Emails.normalize}, as for sign-in.
 *
 * @param email the address as typed
 */
public record PasswordResetReq(@NotBlank @Size(max = MAX_EMAIL_LENGTH) String email) {

    /**
     * Describes the request with the email masked by {@code Emails.mask}, so it never reaches a log in full.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(PASSWORD_RESET_REQUEST_TO_STRING_FORMAT, Emails.mask(email));
    }
}
