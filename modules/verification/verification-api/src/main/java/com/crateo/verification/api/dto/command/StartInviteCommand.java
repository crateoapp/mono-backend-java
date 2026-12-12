package com.crateo.verification.api.dto.command;

import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITER_NAME;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITE_ID;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.START_INVITE_COMMAND_TO_STRING_FORMAT;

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
 * Sends {@code email} a link to accept invite {@code inviteId}. Any earlier link for the same invite stops working; a
 * retry with the same key returns the first result without sending again.
 *
 * <p>The token belongs to the invite, not a user, since the invitee may have no account yet. {@code email} and the
 * names are personal data, so {@code toString} shows none of them; VerificationModule uses them only to send the email
 * and does not store them.
 *
 * @param idempotencyKey the command's key; a repeat returns the first result
 * @param inviteId       the invite the link accepts, owned by AuthModule
 * @param email          the invitee's address, where the link is sent
 * @param inviterName    the inviting user's first name, for the email
 * @param businessName   the business the invitee is asked to join, for the email
 */
public record StartInviteCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull UUID inviteId,
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) @Pattern(regexp = EMAIL_REGEX) String email,
        @NotBlank @Size(max = MAX_FIRST_NAME_LENGTH) String inviterName,
        @NotBlank @Size(max = MAX_BUSINESS_NAME_LENGTH) String businessName
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, {@code email} is blank,
     *                         too long or not shaped like an email address, or a name is blank or too long
     */
    public StartInviteCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(inviteId, FIELD_INVITE_ID);
        Guards.requireNotBlank(email, FIELD_EMAIL);
        Guards.requireMaxLength(email, MAX_EMAIL_LENGTH, FIELD_EMAIL);
        Guards.requireMatches(email, EMAIL_PATTERN, FIELD_EMAIL);
        Guards.requireNotBlank(inviterName, FIELD_INVITER_NAME);
        Guards.requireMaxLength(inviterName, MAX_FIRST_NAME_LENGTH, FIELD_INVITER_NAME);
        Guards.requireNotBlank(businessName, FIELD_BUSINESS_NAME);
        Guards.requireMaxLength(businessName, MAX_BUSINESS_NAME_LENGTH, FIELD_BUSINESS_NAME);
    }

    /**
     * Returns the key and invite only: {@code email} and the names are personal data.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(START_INVITE_COMMAND_TO_STRING_FORMAT, idempotencyKey, inviteId);
    }
}
