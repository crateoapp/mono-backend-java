package com.crateo.platform.core;

/**
 * Constants shared by two or more {@code platform-core} packages. Feature-specific constants live next to their
 * feature: {@code PersistenceConstants}, {@code ProblemConstants}, {@code TenantConstants}, {@code OutboxConstants},
 * {@code IdempotencyConstants}, {@code RetentionConstants} and {@code JobConstants}. Shared contract constants live in
 * {@code platform-contracts}.
 */
public final class CoreConstants {

    /** MDC key Spring Boot's tracing uses for the current trace ID. */
    public static final String MDC_TRACE_ID = "traceId";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_MODULE = "module";
    public static final String FIELD_CLOCK = "clock";
    public static final String FIELD_DATA_SOURCE = "dataSource";
    public static final String FIELD_JDBC = "jdbc";
    public static final String FIELD_REPOSITORY = "repository";
    public static final String FIELD_JSON_MAPPER = "jsonMapper";
    public static final String FIELD_WORK = "work";

    /**
     * Not instantiable.
     */
    private CoreConstants() {
    }
}
