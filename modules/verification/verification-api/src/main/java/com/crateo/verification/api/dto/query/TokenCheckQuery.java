package com.crateo.verification.api.dto.query;

import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.TOKEN_CHECK_QUERY_TO_STRING_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.verification.api.enums.VerificationPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Asks whether a token would still be accepted for {@code purpose}, without using it, e.g. so a page renders its form
 * only for a live link. {@code toString} never shows the token.
 *
 * @param purpose what the token must have been issued for
 * @param token   the token from the link
 */
public record TokenCheckQuery(
        @NotNull VerificationPurpose purpose,
        @NotBlank @Size(max = MAX_TOKEN_LENGTH) String token
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null, or {@code token} is
     *                         blank or longer than {@code MAX_TOKEN_LENGTH}
     */
    public TokenCheckQuery {
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
        Guards.requireNotBlank(token, FIELD_TOKEN);
        Guards.requireMaxLength(token, MAX_TOKEN_LENGTH, FIELD_TOKEN);
    }

    /**
     * Returns the purpose only: the token is a secret.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(TOKEN_CHECK_QUERY_TO_STRING_FORMAT, purpose);
    }
}
