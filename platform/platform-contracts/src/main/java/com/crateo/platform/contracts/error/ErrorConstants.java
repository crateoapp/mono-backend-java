package com.crateo.platform.contracts.error;

/**
 * Constants for error codes: the platform-wide module prefix, the code separator and the HTTP statuses
 * that {@code ErrorCode} values map to.
 */
public final class ErrorConstants {

    /** Module prefix of the platform-wide error codes. */
    public static final String COMMON_MODULE = "COMMON";

    /** Separator between the module prefix and the error name, e.g. {@code INVENTORY_INSUFFICIENT_STOCK}. */
    public static final String ERROR_CODE_SEPARATOR = "_";

    public static final int HTTP_BAD_REQUEST = 400;
    public static final int HTTP_UNAUTHORIZED = 401;
    public static final int HTTP_FORBIDDEN = 403;
    public static final int HTTP_NOT_FOUND = 404;
    public static final int HTTP_METHOD_NOT_ALLOWED = 405;
    public static final int HTTP_NOT_ACCEPTABLE = 406;
    public static final int HTTP_CONFLICT = 409;
    public static final int HTTP_UNSUPPORTED_MEDIA_TYPE = 415;
    public static final int HTTP_UNPROCESSABLE_CONTENT = 422;
    public static final int HTTP_TOO_MANY_REQUESTS = 429;
    public static final int HTTP_INTERNAL_SERVER_ERROR = 500;
    public static final int HTTP_SERVICE_UNAVAILABLE = 503;

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_ERROR_CODE = "errorCode";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private ErrorConstants() {
    }
}
