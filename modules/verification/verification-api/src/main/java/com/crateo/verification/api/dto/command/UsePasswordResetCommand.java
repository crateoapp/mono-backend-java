package com.crateo.verification.api.dto.command;

import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.USE_PASSWORD_RESET_COMMAND_TO_STRING;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Uses a password-reset token from the link {@code StartPasswordResetCommand} sent. A token works exactly once.
 *
 * <p>Unlike every other command, this one has no idempotency key and a repeat never returns the first result: the
 * result lets the caller change the password, so a used link must be refused every time, even to a retry after a
 * lost response. {@code toString} never shows the token.
 *
 * @param token the token from the link
 */
public record UsePasswordResetCommand(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code token} is null, blank or longer than
     *                         {@code MAX_TOKEN_LENGTH}
     */
    public UsePasswordResetCommand {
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
        return USE_PASSWORD_RESET_COMMAND_TO_STRING;
    }
}
