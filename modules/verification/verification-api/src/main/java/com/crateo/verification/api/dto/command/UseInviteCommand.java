package com.crateo.verification.api.dto.command;

import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.USE_INVITE_COMMAND_TO_STRING;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Uses an invite token from the link {@code StartInviteCommand} sent. A token works exactly once, and, as with
 * {@code UsePasswordResetCommand}, there is no idempotency key: a used link is refused every time. {@code toString}
 * never shows the token.
 *
 * @param token the token from the link
 */
public record UseInviteCommand(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code token} is null, blank or longer than
     *                         {@code MAX_TOKEN_LENGTH}
     */
    public UseInviteCommand {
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
        return USE_INVITE_COMMAND_TO_STRING;
    }
}
