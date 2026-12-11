package com.crateo.verification.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_EXPIRES_AT;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_CHALLENGE_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/**
 * The result of {@code VerificationApi.startEmailVerification}.
 *
 * @param challengeId the ID of the stored challenge, for support and tracing
 * @param expiresAt   when the link stops working
 */
public record StartEmailVerificationResult(@NotNull UUID challengeId, @NotNull Instant expiresAt) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null
     */
    public StartEmailVerificationResult {
        Guards.requireNonNull(challengeId, FIELD_CHALLENGE_ID);
        Guards.requireNonNull(expiresAt, FIELD_EXPIRES_AT);
    }
}
