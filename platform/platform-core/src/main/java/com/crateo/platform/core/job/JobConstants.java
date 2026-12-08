package com.crateo.platform.core.job;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Constants for cron jobs and their Redis lock: the job name shape, the lock key and release script, the lock
 * limits, and the job messages and field names.
 */
public final class JobConstants {

    /* ---------- Job names and locks ---------- */
    /** Upper-case SNAKE_CASE, e.g. {@code RETENTION} or {@code INVOICE_SAGA_RECOVERY}. */
    public static final Pattern JOB_NAME_PATTERN = Pattern.compile("^[A-Z][A-Z0-9]*+(?:_[A-Z0-9]++)*+$");
    /** One Redis key per job, shared by every instance: {@code crateo:platform:job:<name>}. */
    public static final String JOB_LOCK_KEY_FORMAT = "crateo:platform:job:%s";
    /** Deletes the lock only when it still holds this run's token, so a run never frees another instance's lock. */
    public static final String RELEASE_JOB_LOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
    /** What the release script returns when it deleted the lock. */
    public static final long JOB_LOCK_RELEASED = 1L;

    /* ---------- Lock limits ---------- */
    public static final long MIN_JOB_LOCK_TTL_SECONDS = 1L;
    public static final Duration MIN_JOB_LOCK_TTL = Duration.ofSeconds(MIN_JOB_LOCK_TTL_SECONDS);
    public static final int MIN_JOB_LOCK_ATTEMPTS = 1;
    /** With {@code MAX_JOB_LOCK_RETRY_DELAY}, bounds a run's wait for Redis to four waits of 30s: two minutes. */
    public static final int MAX_JOB_LOCK_ATTEMPTS = 5;
    public static final long MAX_JOB_LOCK_RETRY_DELAY_SECONDS = 30L;
    /** The longest wait before any retry; a growing delay stops here. */
    public static final Duration MAX_JOB_LOCK_RETRY_DELAY = Duration.ofSeconds(MAX_JOB_LOCK_RETRY_DELAY_SECONDS);
    /** Attempts are counted from 1 in logs, so "attempt 1 of 4" is the first try. */
    public static final int FIRST_LOCK_ATTEMPT = 1;
    public static final double MIN_JOB_LOCK_RETRY_MULTIPLIER = 1.0;
    /** The same minimum as text, for {@code @DecimalMin}. */
    public static final String MIN_JOB_LOCK_RETRY_MULTIPLIER_TEXT = "1.0";

    /* ---------- Messages (String.format) ---------- */
    public static final String MSG_INVALID_CRON = "is not a valid cron expression";
    public static final String MSG_JOB_INVALID_CRON = "Job %s has an invalid cron expression '%s'";
    public static final String MSG_JOB_INVALID_NAME =
            "Job name '%s' must be upper-case SNAKE_CASE, e.g. RETENTION or INVOICE_SAGA_RECOVERY";
    public static final String MSG_JOB_DUPLICATE_NAME = "More than one job is named %s; job names must be unique";
    public static final String MSG_JOB_BLANK_LOCK_KEY = "Job %s has a blank lock key";
    public static final String MSG_JOB_INVALID_LOCK_TTL = "Job %s has a lock TTL of %s; it must be at least %d second";
    public static final String MSG_JOB_INVALID_LOCK_ATTEMPTS =
            "Job %s has %d lock attempts; it must have between %d and %d";
    public static final String MSG_JOB_INVALID_LOCK_RETRY_DELAY =
            "Job %s has a lock retry delay of %s; it must be between zero and %s";
    public static final String MSG_JOB_INVALID_LOCK_RETRY_MULTIPLIER =
            "Job %s has a lock retry multiplier of %s; it must be at least %s";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_JOBS = "jobs";
    public static final String FIELD_JOB_LOCK = "jobLock";
    public static final String FIELD_REDIS = "redis";
    public static final String FIELD_LOCK_KEY = "lockKey";
    public static final String FIELD_LOCK_TOKEN = "lockToken";
    public static final String FIELD_LOCK_TTL = "lockTtl";

    /**
     * Not instantiable.
     */
    private JobConstants() {
    }
}
