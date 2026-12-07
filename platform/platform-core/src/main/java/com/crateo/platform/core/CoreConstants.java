package com.crateo.platform.core;

/**
 * Constants for {@code platform-core}. Shared contract constants (error codes, page sizes, field names) live in
 * {@code com.crateo.platform.contracts.Constants}; this class holds only what the Spring-side platform needs.
 */
public final class CoreConstants {

    /* ---------- Database settings (crateo.db.*) ---------- */
    public static final String DB_PROPERTIES_PREFIX = "crateo.db";
    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65_535;
    /** Design doc §5: pools stay small (3–10) so nine pools fit the cluster's connection limit. */
    public static final int MIN_POOL_SIZE = 1;
    public static final int MAX_POOL_SIZE = 10;
    public static final int MIN_IDLE_CONNECTIONS = 0;
    /** {@code @DefaultValue} takes text, so the defaults are kept as strings. */
    public static final String DEFAULT_MAX_POOL_SIZE = "5";
    public static final String DEFAULT_MIN_IDLE = "1";
    public static final String DEFAULT_CONNECTION_TIMEOUT = "5s";
    public static final String DEFAULT_IDLE_TIMEOUT = "10m";
    public static final String DEFAULT_MAX_LIFETIME = "30m";
    public static final String DEFAULT_LEAK_DETECTION_THRESHOLD = "0s";
    public static final String MASKED_SECRET = "****";
    public static final String MODULE_DB_TO_STRING_FORMAT =
            "ModuleDatabaseProperties[schema=%s, username=%s, password=%s, maxPoolSize=%d, minIdle=%d]";

    /* ---------- Per-module persistence ---------- */
    public static final String JDBC_URL_FORMAT = "jdbc:mysql://%s:%d/%s";
    public static final String JDBC_URL_WITH_PARAMETERS_FORMAT = "%s?%s";
    public static final String POOL_NAME_FORMAT = "crateo-%s";
    /** Design doc §5: READ COMMITTED avoids MySQL's default gap locks, which deadlock under concurrent inserts. */
    public static final String TRANSACTION_ISOLATION = "TRANSACTION_READ_COMMITTED";
    public static final String CHANGELOG_PATH_FORMAT = "classpath:db/changelog/%s/db.changelog-master.yaml";
    public static final String HIBERNATE_SCHEMA_ACTION_NONE = "none";
    public static final String UTC = "UTC";
    public static final int JDBC_BATCH_SIZE = 50;

    /* ---------- Problem details (RFC 9457 error responses) ---------- */
    public static final String PROBLEM_CODE = "code";
    public static final String PROBLEM_TRACE_ID = "traceId";
    public static final String PROBLEM_ERRORS = "errors";
    /** MDC key Spring Boot's tracing uses for the current trace ID. */
    public static final String MDC_TRACE_ID = "traceId";
    /** Client-visible details. Fixed text, so parser or framework internals are never echoed to clients. */
    public static final String DETAIL_INVALID_REQUEST = "The request has invalid values; see errors";
    public static final String DETAIL_UNREADABLE_BODY = "The request body is missing or is not valid JSON";
    public static final String DETAIL_INTERNAL_ERROR = "An unexpected error occurred";
    /** Used when a constraint has no message, so a field error always says something. */
    public static final String MSG_INVALID_VALUE = "is invalid";
    /** Field name reported when an error names no field or parameter. */
    public static final String FIELD_UNNAMED = "request";

    /* ---------- Messages (String.format) ---------- */
    public static final String MSG_MISSING_MODULE_DB = "No database settings for module %s: add %s.modules.%s";
    public static final String FIELD_MODULE = "module";
    public static final String FIELD_PACKAGE_TO_SCAN = "packageToScan";

    /**
     * Not instantiable.
     */
    private CoreConstants() {
    }
}
