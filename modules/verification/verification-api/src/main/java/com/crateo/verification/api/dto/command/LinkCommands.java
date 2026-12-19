package com.crateo.verification.api.dto.command;

import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_FIRST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The checks shared by the commands that send a user a link by email.
 */
final class LinkCommands {

    /**
     * Not instantiable.
     */
    private LinkCommands() {
    }

    /**
     * Checks the components of a command that emails a user a link.
     *
     * @param idempotencyKey the command's key
     * @param userId         the user the link is for
     * @param email          the address the link is sent to
     * @param firstName      the user's first name, for the greeting
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, {@code email} is blank,
     *                         longer than {@code MAX_EMAIL_LENGTH} or not shaped like an email address, or
     *                         {@code firstName} is blank or longer than {@code MAX_FIRST_NAME_LENGTH}
     */
    static void requireValid(
            @Nullable IdempotencyKey idempotencyKey,
            @Nullable UUID userId,
            @Nullable String email,
            @Nullable String firstName
    ) {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireMaxLength(email, MAX_EMAIL_LENGTH, FIELD_EMAIL);
        Guards.requireMatches(email, EMAIL_PATTERN, FIELD_EMAIL);
        Guards.requireNotBlank(firstName, FIELD_FIRST_NAME);
        Guards.requireMaxLength(firstName, MAX_FIRST_NAME_LENGTH, FIELD_FIRST_NAME);
    }
}
