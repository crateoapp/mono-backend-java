package com.crateo.verification.api.dto.result;

import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITE_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The result of {@code VerificationApi.useInvite}.
 *
 * @param inviteId the invite that may now be accepted
 */
public record UseInviteResult(@NotNull UUID inviteId) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code inviteId} is null
     */
    public UseInviteResult {
        Guards.requireNonNull(inviteId, FIELD_INVITE_ID);
    }
}
