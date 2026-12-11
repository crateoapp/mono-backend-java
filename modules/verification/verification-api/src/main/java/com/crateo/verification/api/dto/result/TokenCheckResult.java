package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.MSG_TOKEN_CHECK_INCONSISTENT;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The result of {@code VerificationApi.checkToken}. An unknown, expired, used or replaced token is simply not valid:
 * the result never says which, so it gives nothing away about the token or its user.
 *
 * @param valid     whether the token would be accepted now
 * @param expiresAt when the token stops working; set exactly when {@code valid}
 */
public record TokenCheckResult(boolean valid, @Nullable Instant expiresAt) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code expiresAt} is null for a valid token,
     *                         or set for an invalid one
     */
    public TokenCheckResult {
        if (valid != Objects.nonNull(expiresAt)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_TOKEN_CHECK_INCONSISTENT, valid));
        }
    }

    /**
     * Returns the result for a token that would be accepted.
     *
     * @param expiresAt when the token stops working
     * @return a valid result
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code expiresAt} is null
     */
    public static TokenCheckResult accepted(@NotNull Instant expiresAt) {
        return new TokenCheckResult(true, expiresAt);
    }

    /**
     * Returns the result for a token that would be refused, for any reason.
     *
     * @return an invalid result, with no expiry
     */
    public static TokenCheckResult refused() {
        return new TokenCheckResult(false, null);
    }
}
