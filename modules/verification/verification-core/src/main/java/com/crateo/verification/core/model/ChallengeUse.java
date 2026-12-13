package com.crateo.verification.core.model;

import static com.crateo.verification.api.VerificationApiConstants.FIELD_PURPOSE;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_TOKEN;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static com.crateo.verification.core.constant.ChallengeConstants.CHALLENGE_USE_TO_STRING_FORMAT;
import static com.crateo.verification.core.constant.ChallengeConstants.MSG_IDEMPOTENT_REQUEST_MISMATCH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.verification.api.enums.VerificationPurpose;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Objects;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A token to use once for {@code purpose}, idempotently per key when {@code runIdempotently}.
 *
 * @param purpose           what the token must have been issued for
 * @param token             the token from the link
 * @param runIdempotently   whether a repeat with the same key returns the first result
 * @param idempotentRequest the command's operation, key and request; set exactly when {@code runIdempotently}
 */
public record ChallengeUse(
        @NotNull VerificationPurpose purpose,
        @NotBlank @Size(max = MAX_TOKEN_LENGTH) String token,
        boolean runIdempotently,
        @Nullable @Valid IdempotentRequest idempotentRequest
) {

    /**
     * Bean Validation doesn't run when a record is built, so these checks make sure no invalid use exists.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code purpose} is null, {@code token} is
     *                         blank or longer than {@code MAX_TOKEN_LENGTH}, or {@code idempotentRequest} is set
     *                         when {@code runIdempotently} is false or missing when it is true
     */
    public ChallengeUse {
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
        Guards.requireNotBlank(token, FIELD_TOKEN);
        Guards.requireMaxLength(token, MAX_TOKEN_LENGTH, FIELD_TOKEN);
        if (runIdempotently != Objects.nonNull(idempotentRequest)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_IDEMPOTENT_REQUEST_MISMATCH, runIdempotently));
        }
    }

    /**
     * Returns a use that a repeat with the same key answers with the first result.
     *
     * @param token             the token from the link
     * @param purpose           what the token must have been issued for
     * @param idempotentRequest the command's operation, key and request
     * @return an idempotent use
     */
    public static ChallengeUse idempotent(
            @NotBlank String token,
            @NotNull VerificationPurpose purpose,
            @NotNull IdempotentRequest idempotentRequest
    ) {
        return new ChallengeUse(purpose, token, true, idempotentRequest);
    }

    /**
     * Returns a use with no idempotency, so a used token is refused every time.
     *
     * @param token   the token from the link
     * @param purpose what the token must have been issued for
     * @return a use that runs once
     */
    public static ChallengeUse once(@NotBlank String token, @NotNull VerificationPurpose purpose) {
        return new ChallengeUse(purpose, token, false, null);
    }

    /**
     * Describes the use without {@code token}.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(CHALLENGE_USE_TO_STRING_FORMAT, purpose, runIdempotently, idempotentRequest);
    }
}
