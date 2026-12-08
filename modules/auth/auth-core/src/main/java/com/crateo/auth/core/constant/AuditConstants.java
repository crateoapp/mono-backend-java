package com.crateo.auth.core.constant;

/**
 * Constants for the security audit log: the settings' defaults, the table and its columns, and the field names.
 */
public final class AuditConstants {

    /* ---------- Settings ---------- */
    /** Client IPs are personal data (NDPA 2023), kept only long enough to investigate an attack. */
    public static final String DEFAULT_AUDIT_IP_RETENTION = "90d";
    public static final long MIN_AUDIT_IP_RETENTION_DAYS = 1L;

    /* ---------- Table and columns ---------- */
    public static final String TABLE_SECURITY_AUDIT_EVENT = "security_audit_event";
    public static final String COLUMN_ACTION = "action";
    public static final String COLUMN_OUTCOME = "outcome";
    public static final String COLUMN_CLIENT_IP = "client_ip";
    public static final String COLUMN_CLIENT_IP_PURGE_AT = "client_ip_purge_at";
    /** Longest IP address text (IPv6 with an embedded IPv4 address). */
    public static final int MAX_CLIENT_IP_LENGTH = 45;
    public static final String PARAM_NOW = "now";
    public static final String PARAM_LIMIT = "limit";
    /** Oldest first along {@code ix_security_audit_ip_purge}, which skips rows already cleared. */
    public static final String SQL_CLEAR_EXPIRED_CLIENT_IPS = "UPDATE security_audit_event SET client_ip = NULL, "
            + "client_ip_purge_at = NULL WHERE client_ip_purge_at < :" + PARAM_NOW + " ORDER BY client_ip_purge_at "
            + "LIMIT :" + PARAM_LIMIT;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ENTRY = "entry";
    public static final String FIELD_IP_RETENTION = "ipRetention";
    public static final String FIELD_CLOCK = "clock";
    public static final String FIELD_PROPERTIES = "properties";
    public static final String FIELD_REPOSITORY = "repository";

    /**
     * Not instantiable.
     */
    private AuditConstants() {
    }
}
