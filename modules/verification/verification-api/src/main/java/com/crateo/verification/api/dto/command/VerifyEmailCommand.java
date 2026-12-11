package com.crateo.verification.api.dto.command;

import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.VERIFY_EMAIL_COMMAND_TO_STRING_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Uses an email-verification token from the link {@code StartEmailVerificationCommand} sent. A token works once.
 *
 * <p>Derive {@code idempotencyKey} from the token, e.g. its SHA-256 in hex, so a retry after a failure further along
 * returns the first result instead of finding the token already used. {@code toString} never shows the token.
 *
 * @param idempotencyKey the command's key; a repeat returns the first result
 * @param token          the token from the link
 */
public record VerifyEmailCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotBlank @Size(max = MAX_TOKEN_LENGTH) String token
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, or {@code token} is
     *                         blank or longer than {@code MAX_TOKEN_LENGTH}
     */
    public VerifyEmailCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNotBlank(token, FIELD_TOKEN);
        Guards.requireMaxLength(token, MAX_TOKEN_LENGTH, FIELD_TOKEN);
    }

    /**
     * Returns the key only: the token is a secret.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(VERIFY_EMAIL_COMMAND_TO_STRING_FORMAT, idempotencyKey);
    }
}
