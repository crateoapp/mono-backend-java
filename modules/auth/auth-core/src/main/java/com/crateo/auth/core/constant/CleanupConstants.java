package com.crateo.auth.core.constant;

/**
 * Constants for the auth cleanup job: its name, schedule defaults, task names and the sign-up retention.
 */
public final class CleanupConstants {

    /** The job's name, and so its Redis lock key {@code crateo:platform:job:AUTH_CLEANUP}. */
    public static final String AUTH_CLEANUP_JOB_NAME = "AUTH_CLEANUP";
    /** {@code @DefaultValue} takes text. Half an hour after the platform's retention job, so the two don't overlap. */
    public static final String DEFAULT_CLEANUP_CRON = "0 30 3 * * *";
    public static final String DEFAULT_CLEANUP_ZONE = "Africa/Lagos";
    public static final String TASK_EXPIRED_REFRESH_TOKENS = "expired refresh tokens";
    public static final String TASK_AUDIT_CLIENT_IPS = "audit client IPs";
    public static final String TASK_COMPLETED_SIGN_UPS = "completed sign-ups";
    /** Long enough to look into a recent sign-up; after that nothing reads a completed row. */
    public static final String DEFAULT_SIGN_UP_RETENTION = "30d";
    public static final long MIN_SIGN_UP_RETENTION_DAYS = 1L;

    /**
     * Not instantiable.
     */
    private CleanupConstants() {
    }
}
