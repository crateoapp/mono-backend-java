package com.crateo.verification.api.dto.command;

import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_FIRST_NAME;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.START_EMAIL_VERIFICATION_COMMAND_TO_STRING_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * Sends {@code email} a link that proves the user owns it. Any earlier link for the same user stops working; a retry
 * with the same key returns the first result without sending again.
 *
 * <p>{@code email} and {@code firstName} are personal data, so {@code toString} shows neither. VerificationModule
 * uses them only to send the email and does not store them.
 *
 * @param idempotencyKey the command's key; a repeat returns the first result
 * @param userId         the user whose address is being verified
 * @param email          the address to verify, where the link is sent
 * @param firstName      the user's first name, for the email's greeting
 */
public record StartEmailVerificationCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull UUID userId,
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) @Pattern(regexp = EMAIL_REGEX) String email,
        @NotBlank @Size(max = MAX_FIRST_NAME_LENGTH) String firstName
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, {@code email} is blank,
     *                         longer than {@code MAX_EMAIL_LENGTH} or not shaped like an email address, or
     *                         {@code firstName} is blank or longer than {@code MAX_FIRST_NAME_LENGTH}
     */
    public StartEmailVerificationCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireMaxLength(email, MAX_EMAIL_LENGTH, FIELD_EMAIL);
        Guards.requireMatches(email, EMAIL_PATTERN, FIELD_EMAIL);
        Guards.requireNotBlank(firstName, FIELD_FIRST_NAME);
        Guards.requireMaxLength(firstName, MAX_FIRST_NAME_LENGTH, FIELD_FIRST_NAME);
    }

    /**
     * Returns the key and user only: {@code email} and {@code firstName} are personal data.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(START_EMAIL_VERIFICATION_COMMAND_TO_STRING_FORMAT, idempotencyKey, userId);
    }
}
