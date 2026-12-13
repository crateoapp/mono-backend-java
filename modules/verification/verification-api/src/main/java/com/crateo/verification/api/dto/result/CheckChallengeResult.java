package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.MSG_TOKEN_CHECK_INCONSISTENT;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The result of {@code VerificationApi.checkToken}. It never says why a token is not valid, so it gives nothing away
 * about the token or its user.
 *
 * @param valid     whether the token would be accepted now
 * @param subjectId the user or invite the token was issued for; set exactly when {@code valid}
 * @param expiresAt when the token stops working; set exactly when {@code valid}
 */
public record CheckChallengeResult(boolean valid, @Nullable UUID subjectId, @Nullable Instant expiresAt) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code subjectId} or {@code expiresAt} is
     *                         null for a valid token, or set for an invalid one
     */
    public CheckChallengeResult {
        if (valid != Objects.nonNull(subjectId) || valid != Objects.nonNull(expiresAt)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_TOKEN_CHECK_INCONSISTENT, valid));
        }
    }

    /**
     * Returns the result for a token that would be accepted for {@code subjectId}.
     *
     * @param subjectId the user or invite
     * @param expiresAt when the token stops working
     * @return a valid result
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null
     */
    public static CheckChallengeResult accepted(@NotNull UUID subjectId, @NotNull Instant expiresAt) {
        return new CheckChallengeResult(true, subjectId, expiresAt);
    }

    /**
     * Returns the result for a token that would be refused, for any reason.
     *
     * @return an invalid result, with no subject or expiry
     */
    public static CheckChallengeResult refused() {
        return new CheckChallengeResult(false, null, null);
    }
}
