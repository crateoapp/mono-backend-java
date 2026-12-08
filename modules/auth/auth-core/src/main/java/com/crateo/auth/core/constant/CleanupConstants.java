package com.crateo.auth.core.constant;

/**
 * Constants for the auth cleanup job: its name, schedule defaults and field names.
 */
public final class CleanupConstants {

    /** The job's name, and so its Redis lock key {@code crateo:platform:job:AUTH_CLEANUP}. */
    public static final String AUTH_CLEANUP_JOB_NAME = "AUTH_CLEANUP";
    /** {@code @DefaultValue} takes text. Half an hour after the platform's retention job, so the two don't overlap. */
    public static final String DEFAULT_CLEANUP_CRON = "0 30 3 * * *";
    public static final String DEFAULT_CLEANUP_ZONE = "Africa/Lagos";
    public static final String FIELD_CLEANUP = "cleanup";
    public static final String FIELD_PROPERTIES = "properties";
    public static final String TASK_EXPIRED_REFRESH_TOKENS = "expired refresh tokens";
    public static final String TASK_AUDIT_CLIENT_IPS = "audit client IPs";

    /**
     * Not instantiable.
     */
    private CleanupConstants() {
    }
}
