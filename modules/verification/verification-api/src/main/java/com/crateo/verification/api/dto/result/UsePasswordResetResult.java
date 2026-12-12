package com.crateo.verification.api.dto.result;

import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code VerificationApi.usePasswordReset}.
 *
 * @param userId the user who may now set a new password
 */
public record UsePasswordResetResult(@NotNull UUID userId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code userId} is null
     */
    public UsePasswordResetResult {
        Guards.requireNonNull(userId, FIELD_USER_ID);
    }
}
