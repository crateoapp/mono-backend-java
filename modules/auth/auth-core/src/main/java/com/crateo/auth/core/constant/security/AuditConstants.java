package com.crateo.auth.core.constant.security;


/**
 * Constants for the security audit log: the settings' defaults, the table and its columns, and the field names.
 */
public final class AuditConstants {

    /* ---------- Settings ---------- */
    /** Client IPs are personal data (NDPA 2023), kept only long enough to investigate an attack. */
    public static final String DEFAULT_AUDIT_IP_RETENTION = "90d";
    public static final long MIN_AUDIT_IP_RETENTION_DAYS = 1L;

    /* ---------- Audit pool ---------- */
    /** Bean name of the pool that writes async audit entries and entries recorded inside a transaction. */
    public static final String AUTH_AUDIT_EXECUTOR = "authAuditExecutor";
    public static final String AUDIT_EXECUTOR_THREAD_PREFIX = "crateo-audit-";

    /* ---------- Table and columns ---------- */
    public static final String TABLE_SECURITY_AUDIT_EVENT = "security_audit_event";
    public static final String COLUMN_ACTION = "action";
    public static final String COLUMN_OUTCOME = "outcome";
    public static final String COLUMN_CLIENT_IP = "client_ip";
    public static final String COLUMN_CLIENT_IP_PURGE_AT = "client_ip_purge_at";
    /** Longest IP address text (IPv6 with an embedded IPv4 address). */
    public static final int MAX_CLIENT_IP_LENGTH = 45;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ENTRY = "entry";
    public static final String FIELD_IP_RETENTION = "ipRetention";

    /**
     * Not instantiable.
     */
    private AuditConstants() {
    }
}
