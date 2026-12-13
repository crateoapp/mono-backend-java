package com.crateo.auth.core.dto.request.signup;

import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.VERIFY_EMAIL_REQUEST_TO_STRING;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Body of {@code POST /email/verify}: the token from the verification link, which the web app's page reads from the
 * link and posts, so the token never sits in this API's access logs.
 *
 * @param token the token from the link
 */
public record VerifyEmailReq(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token) {

    /**
     * Describes the request without the token, so it never reaches a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return VERIFY_EMAIL_REQUEST_TO_STRING;
    }
}
