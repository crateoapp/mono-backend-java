package com.crateo.auth.core.dto.request.session;

import static com.crateo.auth.core.constant.AuthWebConstants.REFRESH_REQUEST_TO_STRING;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /token/refresh} and {@code POST /sign-out} for clients other than the web app, which send the
 * refresh token in the cookie instead. The token is deliberately unconstrained here: a missing, blank or over-long
 * token is refused by the service with {@code AUTH_INVALID_REFRESH_TOKEN} (refresh) or ignored (sign-out), the same as
 * any other bad token, and the service checks the length before hashing or querying anything.
 *
 * @param refreshToken the refresh token, if the client sent one
 */
public record RefreshReq(@Nullable String refreshToken) {

    /**
     * Describes the request without its token, so it never reaches a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return REFRESH_REQUEST_TO_STRING;
    }
}
