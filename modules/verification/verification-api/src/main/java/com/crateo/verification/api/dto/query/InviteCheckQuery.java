package com.crateo.verification.api.dto.query;

import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.INVITE_CHECK_QUERY_TO_STRING;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Asks which invite a token would accept, without using it, so the accept page can show the right form.
 * {@code toString} never shows the token.
 *
 * @param token the token from the invite link
 */
public record InviteCheckQuery(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code token} is null, blank or longer than
     *                         {@code MAX_TOKEN_LENGTH}
     */
    public InviteCheckQuery {
        Guards.requireNotBlank(token, FIELD_TOKEN);
        Guards.requireMaxLength(token, MAX_TOKEN_LENGTH, FIELD_TOKEN);
    }

    /**
     * Returns a description without the token, which is a secret.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return INVITE_CHECK_QUERY_TO_STRING;
    }
}
