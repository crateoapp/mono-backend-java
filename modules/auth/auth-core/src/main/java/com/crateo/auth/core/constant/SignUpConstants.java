package com.crateo.auth.core.constant;

import com.crateo.auth.core.enums.SignUpStatus;
import java.util.List;

/**
 * Constants for owner sign-up: the table, the saga's statuses, its after-commit executor and recovery job, and the
 * log-safe text. The job's time zone is the platform's {@code DEFAULT_RETENTION_ZONE}.
 */
public final class SignUpConstants {

    /* ---------- Table and columns ---------- */
    public static final String TABLE_SIGN_UP = "sign_up";
    public static final String COLUMN_BUSINESS_NAME = "business_name";

    /* ---------- Saga ---------- */
    /** The statuses a run may claim once {@code next_attempt_at} has passed: every one with a step left. */
    public static final List<String> OPEN_STATUSES = List.of(SignUpStatus.USER_CREATED.name(),
            SignUpStatus.BUSINESS_CREATED.name(), SignUpStatus.LOCATION_CREATED.name(),
            SignUpStatus.MEMBERSHIP_CREATED.name());
    /** The number of a sign-up's first run; run {@code n} failing waits {@code retryDelays[n - 1]}. */
    public static final int FIRST_ATTEMPT = 1;
    /** How long a claimed sign-up stays reserved for its run; far longer than its four steps take. */
    public static final String DEFAULT_SIGN_UP_LEASE = "2m";
    public static final long MIN_SIGN_UP_LEASE_SECONDS = 30L;
    /** The waits before each retry: a sign-up is run once, then once more after each wait, then marked failed. */
    public static final String DEFAULT_SIGN_UP_RETRY_DELAY_1 = "1m";
    public static final String DEFAULT_SIGN_UP_RETRY_DELAY_2 = "5m";
    public static final String DEFAULT_SIGN_UP_RETRY_DELAY_3 = "30m";
    public static final String DEFAULT_SIGN_UP_RETRY_DELAY_4 = "2h";
    public static final long MIN_SIGN_UP_RETRY_DELAY_SECONDS = 1L;

    /* ---------- After-commit executor ---------- */
    public static final String AUTH_SIGN_UP_EXECUTOR = "authSignUpExecutor";
    public static final String SIGN_UP_EXECUTOR_THREAD_PREFIX = "crateo-sign-up-";
    public static final String DEFAULT_SIGN_UP_EXECUTOR_CORE_POOL_SIZE = "2";
    public static final String DEFAULT_SIGN_UP_EXECUTOR_MAX_POOL_SIZE = "4";
    public static final String DEFAULT_SIGN_UP_EXECUTOR_QUEUE_CAPACITY = "500";
    public static final String DEFAULT_SIGN_UP_EXECUTOR_AWAIT_TERMINATION = "30s";
    public static final int MIN_SIGN_UP_EXECUTOR_THREADS = 1;
    public static final int MIN_SIGN_UP_EXECUTOR_QUEUE_CAPACITY = 1;

    /* ---------- Recovery job ---------- */
    /** The job's name, and so its Redis lock key {@code crateo:platform:job:SIGN_UP_RECOVERY}. */
    public static final String SIGN_UP_RECOVERY_JOB_NAME = "SIGN_UP_RECOVERY";
    /** Every minute, seconds first. */
    public static final String DEFAULT_SIGN_UP_RECOVERY_CRON = "0 * * * * *";
    public static final String DEFAULT_SIGN_UP_RECOVERY_BATCH_SIZE = "50";
    public static final int MIN_SIGN_UP_RECOVERY_BATCH_SIZE = 1;
    public static final int MAX_SIGN_UP_RECOVERY_BATCH_SIZE = 500;
    public static final String DEFAULT_SIGN_UP_RECOVERY_MAX_BATCHES = "10";
    public static final int MIN_SIGN_UP_RECOVERY_MAX_BATCHES = 1;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_BUSINESS_NAME = "businessName";

    /* ---------- Log-safe text ---------- */
    /** {@code SignUpReq.toString}: the email masked; names and password left out. */
    public static final String SIGN_UP_REQUEST_TO_STRING_FORMAT = "SignUpReq[email=%s, password=****]";
    /** {@code NewSignUp.toString}: the identity's own masked form; the password hash left out. */
    public static final String NEW_SIGN_UP_TO_STRING_FORMAT = "NewSignUp[identity=%s, passwordHash=****]";

    /* ---------- Messages ---------- */
    /** A run's step finished, but another run had moved the sign-up on or claimed it again in the meantime. */
    public static final String MSG_SIGN_UP_CLAIM_LOST = "Sign-up %s lost its claim before %s was recorded";
    /** A run reached a status with no step left; a claim only ever matches open statuses. */
    public static final String MSG_SIGN_UP_NOT_OPEN = "Sign-up %s has no step left after %s";

    /**
     * Not instantiable.
     */
    private SignUpConstants() {
    }
}
