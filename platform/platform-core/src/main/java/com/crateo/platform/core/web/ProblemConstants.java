package com.crateo.platform.core.web;

/**
 * Constants for RFC 9457 error responses: the extra problem-detail keys and the fixed texts clients see.
 */
public final class ProblemConstants {

    public static final String PROBLEM_CODE = "code";
    public static final String PROBLEM_TRACE_ID = "traceId";
    public static final String PROBLEM_ERRORS = "errors";
    /** Client-visible details. Fixed text, so parser or framework internals are never echoed to clients. */
    public static final String DETAIL_INVALID_REQUEST = "The request has invalid values; see errors";
    public static final String DETAIL_UNREADABLE_BODY = "The request body is missing or is not valid JSON";
    public static final String DETAIL_INTERNAL_ERROR = "An unexpected error occurred";
    /** Used when a constraint has no message, so a field error always says something. */
    public static final String MSG_INVALID_VALUE = "is invalid";
    /** Field name reported when an error names no field or parameter. */
    public static final String FIELD_UNNAMED = "request";

    /**
     * Not instantiable.
     */
    private ProblemConstants() {
    }
}
