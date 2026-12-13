package com.crateo.auth.core.dto.request.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.INSPECT_INVITE_REQUEST_TO_STRING;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

/**
 * Body of {@code POST /invites/inspect}.
 *
 * @param token the token from the link
 */
public record InspectInviteReq(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token) {

    /**
     * Describes the request without the token.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return INSPECT_INVITE_REQUEST_TO_STRING;
    }
}
