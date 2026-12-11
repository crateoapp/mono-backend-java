package com.crateo.platform.core;

/**
 * Constants shared by two or more {@code platform-core} packages, or by every module's {@code -core}. Feature-specific
 * constants live next to their feature: {@code PersistenceConstants}, {@code ProblemConstants},
 * {@code TenantConstants}, {@code OutboxConstants}, {@code IdempotencyConstants}, {@code RetentionConstants} and
 * {@code JobConstants}. Shared contract constants live in {@code platform-contracts}.
 */
public final class CoreConstants {

    /** MDC key Spring Boot's tracing uses for the current trace ID. */
    public static final String MDC_TRACE_ID = "traceId";

    /* ---------- Adapter selection ---------- */
    /** The {@code crateo.modules.<module>.mode} value that runs a module's port adapters in this process. */
    public static final String MODE_LOCAL = "local";

    /* ---------- Messages ---------- */
    public static final String MSG_NO_DIGEST = "Message digest %s is not available";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_WORK = "work";

    /**
     * Not instantiable.
     */
    private CoreConstants() {
    }
}
