package com.crateo.auth.core.dto.request.session;

import static com.crateo.auth.core.constant.AuthWebConstants.SIGN_IN_REQUEST_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.password.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;

import com.crateo.auth.core.util.Emails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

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
     * Describes the request with the email masked by {@code Emails.mask} (e.g. {@code s***@gmail.com}) and without the
     * password, so neither reaches a log in full.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(SIGN_IN_REQUEST_TO_STRING_FORMAT, Emails.mask(email));
    }
}
