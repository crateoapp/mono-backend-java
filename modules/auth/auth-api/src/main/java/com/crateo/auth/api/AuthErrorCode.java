package com.crateo.auth.api;

import static com.crateo.auth.api.AuthApiConstants.AUTH_ERROR_MODULE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_CONFLICT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_SERVICE_UNAVAILABLE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNAUTHORIZED;

import com.crateo.platform.contracts.error.ErrorCode;
import org.jspecify.annotations.NonNull;

/**
 * AuthModule's error codes, reported as {@code AUTH_<NAME>}. Too many attempts is reported as the platform's
 * {@code COMMON_RATE_LIMITED}.
 */
public enum AuthErrorCode implements ErrorCode {

    /** Unknown email, wrong password or no active membership: one code, so a client can't tell which. */
    INVALID_CREDENTIALS(HTTP_UNAUTHORIZED),

    /** The refresh token is unknown, expired, revoked or already used; the client must sign in again. */
    INVALID_REFRESH_TOKEN(HTTP_UNAUTHORIZED),

    /** The selection token is invalid or expired, or the chosen business is not one of the user's. */
    INVALID_BUSINESS_SELECTION(HTTP_UNAUTHORIZED),

    /** Too many sign-ins are being checked at once; the client should retry shortly. */
    SIGN_IN_BUSY(HTTP_SERVICE_UNAVAILABLE),

    /** An invite, or its acceptance, named the email of someone already an active member of the business. */
    ALREADY_MEMBER(HTTP_CONFLICT),

    /**
     * An invite, or its acceptance, named the email of a deactivated member of the business, who must be reactivated
     * instead.
     */
    MEMBER_DEACTIVATED(HTTP_CONFLICT),

    /** The invite was already accepted, revoked or replaced, so it can't be accepted now. */
    INVITE_NOT_PENDING(HTTP_CONFLICT),

    /** A user tried to deactivate their own membership. */
    CANNOT_DEACTIVATE_SELF(HTTP_CONFLICT),

    /** The member is the business's only active owner, so they can't be deactivated or stop being an owner. */
    LAST_OWNER(HTTP_CONFLICT);

    private final int httpStatus;

    /**
     * Creates an auth error code bound to {@code httpStatus}.
     *
     * @param httpStatus the HTTP status reported for this code
     */
    AuthErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    @NonNull
    @Override
    public String module() {
        return AUTH_ERROR_MODULE;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}
