package com.crateo.auth.core.dto.request;

import static com.crateo.auth.core.constant.AuthWebConstants.REFRESH_REQUEST_TO_STRING;
import static com.crateo.auth.core.constant.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /token/refresh} and {@code POST /sign-out} for clients other than the web app, which send the
 * refresh token in the cookie instead. A missing token is refused (refresh) or ignored (sign-out) by the service.
 *
 * @param refreshToken the refresh token
 */
public record RefreshReq(@Nullable @Size(max = MAX_REFRESH_TOKEN_LENGTH) String refreshToken) {

    /**
     * Describes the request without its token, so it never reaches a log.
     *
     * @return the masked description
     */
    @Override
    public String toString() {
        return REFRESH_REQUEST_TO_STRING;
    }
}
