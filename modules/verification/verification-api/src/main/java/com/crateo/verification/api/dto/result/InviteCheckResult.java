package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.MSG_INVITE_CHECK_INCONSISTENT;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The result of {@code VerificationApi.checkInvite}. Like {@code TokenCheckResult}, it never says why a token is not
 * valid.
 *
 * @param valid     whether the token would be accepted now
 * @param inviteId  the invite the token accepts; set exactly when {@code valid}
 * @param expiresAt when the token stops working; set exactly when {@code valid}
 */
public record InviteCheckResult(boolean valid, @Nullable UUID inviteId, @Nullable Instant expiresAt) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code inviteId} or {@code expiresAt} is
     *                         null for a valid token, or set for an invalid one
     */
    public InviteCheckResult {
        if (valid != Objects.nonNull(inviteId) || valid != Objects.nonNull(expiresAt)) {
            throw new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                    String.format(MSG_INVITE_CHECK_INCONSISTENT, valid));
        }
    }

    /**
     * Returns the result for a token that would accept {@code inviteId}.
     *
     * @param inviteId  the invite
     * @param expiresAt when the token stops working
     * @return a valid result
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null
     */
    public static InviteCheckResult accepted(@NotNull UUID inviteId, @NotNull Instant expiresAt) {
        return new InviteCheckResult(true, inviteId, expiresAt);
    }

    /**
     * Returns the result for a token that would be refused, for any reason.
     *
     * @return an invalid result, with no invite or expiry
     */
    public static InviteCheckResult refused() {
        return new InviteCheckResult(false, null, null);
    }
}
