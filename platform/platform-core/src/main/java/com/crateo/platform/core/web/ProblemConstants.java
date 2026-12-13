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
    /** Detail of a client error that failed outside the controllers, where nothing more specific is known. */
    public static final String DETAIL_REQUEST_FAILED = "The request could not be processed";
    /** Range of statuses the {@code /error} fallback reports as they are; anything else becomes a {@code 500}. */
    public static final int MIN_ERROR_STATUS = 400;
    public static final int MAX_ERROR_STATUS = 599;
    /** Logged in place of the exception type when a failure carries no exception. */
    public static final String NO_EXCEPTION = "none";
    /** Used when a constraint has no message, so a field error always says something. */
    public static final String MSG_INVALID_VALUE = "is invalid";
    /** Field name reported when an error names no field or parameter. */
    public static final String FIELD_UNNAMED = "request";
    /** Message of a field whose value names no constant of its enum. */
    public static final String MSG_ONE_OF = "must be one of %s";
    public static final String ENUM_NAME_SEPARATOR = ", ";
    /** Joins nested property names in a field path, e.g. {@code roles[0].role}. */
    public static final String FIELD_SEPARATOR = ".";
    /** A list index in a field path, e.g. the {@code [0]} of {@code roles[0].role}. */
    public static final String INDEX_FORMAT = "[%d]";

    /**
     * Not instantiable.
     */
    private ProblemConstants() {
    }
}
