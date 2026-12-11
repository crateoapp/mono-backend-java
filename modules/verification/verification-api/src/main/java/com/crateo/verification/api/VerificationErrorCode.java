package com.crateo.verification.api;

import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_BAD_REQUEST;
import static com.crateo.verification.api.VerificationApiConstants.VERIFICATION_ERROR_MODULE;

import com.crateo.platform.contracts.error.ErrorCode;
import org.jspecify.annotations.NonNull;

/**
 * VerificationModule's error codes, reported as {@code VERIFICATION_<NAME>}.
 */
public enum VerificationErrorCode implements ErrorCode {

    /**
     * The token is unknown, expired, already used or replaced by a newer one: one code, so a client can't tell which.
     */
    TOKEN_INVALID(HTTP_BAD_REQUEST);

    private final int httpStatus;

    /**
     * Creates a verification error code bound to {@code httpStatus}.
     *
     * @param httpStatus the HTTP status reported for this code
     */
    VerificationErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    @NonNull
    @Override
    public String module() {
        return VERIFICATION_ERROR_MODULE;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}
