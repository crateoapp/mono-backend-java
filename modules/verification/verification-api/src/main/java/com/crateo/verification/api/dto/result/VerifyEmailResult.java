package com.crateo.verification.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code VerificationApi.verifyEmail}.
 *
 * @param userId the user whose email address is now verified
 */
public record VerifyEmailResult(@NotNull UUID userId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code userId} is null
     */
    public VerifyEmailResult {
        Guards.requireNonNull(userId, FIELD_USER_ID);
    }
}
