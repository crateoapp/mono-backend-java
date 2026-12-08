package com.crateo.platform.contracts.error;

import static com.crateo.platform.contracts.error.ErrorConstants.COMMON_MODULE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_BAD_REQUEST;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_CONFLICT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_FORBIDDEN;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_INTERNAL_SERVER_ERROR;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_METHOD_NOT_ALLOWED;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_NOT_ACCEPTABLE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_NOT_FOUND;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_SERVICE_UNAVAILABLE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_TOO_MANY_REQUESTS;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNAUTHORIZED;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNPROCESSABLE_CONTENT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNSUPPORTED_MEDIA_TYPE;

/**
 * Platform-wide error codes, reported as {@code COMMON_<NAME>} (e.g. {@code COMMON_VALIDATION_FAILED}).
 */
public enum CommonErrorCode implements ErrorCode {

    VALIDATION_FAILED(HTTP_BAD_REQUEST),
    UNAUTHENTICATED(HTTP_UNAUTHORIZED),
    FORBIDDEN(HTTP_FORBIDDEN),
    NOT_FOUND(HTTP_NOT_FOUND),
    METHOD_NOT_ALLOWED(HTTP_METHOD_NOT_ALLOWED),
    NOT_ACCEPTABLE(HTTP_NOT_ACCEPTABLE),
    UNSUPPORTED_MEDIA_TYPE(HTTP_UNSUPPORTED_MEDIA_TYPE),
    CONFLICT(HTTP_CONFLICT),
    IDEMPOTENCY_KEY_REUSED(HTTP_CONFLICT),
    CURRENCY_MISMATCH(HTTP_UNPROCESSABLE_CONTENT),
    RATE_LIMITED(HTTP_TOO_MANY_REQUESTS),
    INTERNAL_ERROR(HTTP_INTERNAL_SERVER_ERROR),
    MODULE_UNAVAILABLE(HTTP_SERVICE_UNAVAILABLE);

    private final int httpStatus;

    /**
     * Creates a common error code bound to {@code httpStatus}.
     *
     * @param httpStatus the HTTP status reported for this code
     */
    CommonErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    @Override
    public String module() {
        return COMMON_MODULE;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}
