package com.crateo.notification.core.constant;

import com.crateo.notification.core.enums.EmailDeliveryStatus;
import java.util.List;

/**
 * Constants for email delivery: the {@code email_delivery} table and its columns, the templates and their subjects,
 * the after-commit executor, the retry job, the settings' defaults and limits, and the messages.
 */
public final class EmailConstants {

    /* ---------- Table and columns ---------- */
    public static final String TABLE_EMAIL_DELIVERY = "email_delivery";
    public static final String COLUMN_TEMPLATE = "template";
    public static final String COLUMN_RECIPIENT = "recipient";
    public static final String COLUMN_PARAMS = "params";
    public static final String COLUMN_LAST_ERROR = "last_error";
    public static final String COLUMN_SENT_AT = "sent_at";
    /** SQL type of {@code email_delivery.params}: MySQL checks it holds valid JSON. */
    public static final String JSON_COLUMN_DEFINITION = "JSON";
    /** Longest error kept in {@code email_delivery.last_error}; longer ones are cut. */
    public static final int MAX_LAST_ERROR_LENGTH = 500;
    /** {@code last_error}: the exception's class name, then its message. */
    public static final String LAST_ERROR_FORMAT = "%s: %s";

    /* ---------- Templates (classpath templates/email/<name>.html and .txt) ---------- */
    public static final String TEMPLATE_PREFIX = "templates/email/";
    public static final String HTML_TEMPLATE_SUFFIX = ".html";
    public static final String TEXT_TEMPLATE_SUFFIX = ".txt";
    /** Template names read in Thymeleaf's TEXT mode; every other name is read as HTML, which escapes values. */
    public static final String TEXT_TEMPLATE_PATTERN = "*.txt";
    public static final String TEMPLATE_EMAIL_VERIFICATION = "email-verification";
    public static final String SUBJECT_EMAIL_VERIFICATION = "Verify your email address for Crateo";
    public static final String TEMPLATE_EMAIL_VERIFICATION_ACCOUNT_EXISTS = "email-verification-account-exists";
    public static final String SUBJECT_EMAIL_VERIFICATION_ACCOUNT_EXISTS =
            "You already have a Crateo account: verify your email";
    public static final String TEMPLATE_ACCOUNT_EXISTS = "account-exists";
    public static final String SUBJECT_ACCOUNT_EXISTS = "You already have a Crateo account";
    public static final String TEMPLATE_PASSWORD_RESET = "password-reset";
    public static final String SUBJECT_PASSWORD_RESET = "Reset your Crateo password";
    public static final String TEMPLATE_INVITE = "invite";
    public static final String SUBJECT_INVITE = "You're invited to join a business on Crateo";

    /* ---------- Idempotent operations ---------- */
    /** {@code CommandIdempotency} operation of {@code EmailDeliveryService.queue}. */
    public static final String OPERATION_SEND_EMAIL = "notification.send-email";

    /* ---------- Delivery ---------- */
    /** The statuses a sender may claim once {@code next_attempt_at} has passed: waiting, or held by a dead sender. */
    public static final List<String> DUE_STATUSES =
            List.of(EmailDeliveryStatus.PENDING.name(), EmailDeliveryStatus.SENDING.name());
    /** The number of an email's first attempt; attempt {@code n} failing waits {@code retryDelays[n - 1]}. */
    public static final int FIRST_ATTEMPT = 1;
    public static final String NOTIFICATION_EMAIL_FROM = "notificationEmailFrom";
    public static final String DEFAULT_EMAIL_FROM_ADDRESS = "no-reply@crateo.app";
    public static final String DEFAULT_EMAIL_FROM_NAME = "Crateo";
    /** How long a claimed email stays reserved for its sender; longer than the SMTP timeouts added together. */
    public static final String DEFAULT_EMAIL_LEASE = "2m";
    public static final long MIN_EMAIL_LEASE_SECONDS = 30L;
    /** The waits before each retry: an email is tried once, then once more after each wait, then marked failed. */
    public static final String DEFAULT_EMAIL_RETRY_DELAY_1 = "1m";
    public static final String DEFAULT_EMAIL_RETRY_DELAY_2 = "5m";
    public static final String DEFAULT_EMAIL_RETRY_DELAY_3 = "30m";
    public static final String DEFAULT_EMAIL_RETRY_DELAY_4 = "2h";
    public static final long MIN_EMAIL_RETRY_DELAY_SECONDS = 1L;

    /* ---------- After-commit executor ---------- */
    public static final String NOTIFICATION_EMAIL_EXECUTOR = "notificationEmailExecutor";
    public static final String EMAIL_EXECUTOR_THREAD_PREFIX = "crateo-email-";
    public static final String DEFAULT_EMAIL_EXECUTOR_CORE_POOL_SIZE = "2";
    public static final String DEFAULT_EMAIL_EXECUTOR_MAX_POOL_SIZE = "4";
    public static final String DEFAULT_EMAIL_EXECUTOR_QUEUE_CAPACITY = "500";
    public static final String DEFAULT_EMAIL_EXECUTOR_AWAIT_TERMINATION = "30s";
    public static final int MIN_EMAIL_EXECUTOR_THREADS = 1;
    public static final int MIN_EMAIL_EXECUTOR_QUEUE_CAPACITY = 1;

    /* ---------- Retry job ---------- */
    /** The job's name, and so its Redis lock key {@code crateo:platform:job:EMAIL_RETRY}. */
    public static final String EMAIL_RETRY_JOB_NAME = "EMAIL_RETRY";
    public static final String DEFAULT_EMAIL_RETRY_CRON = "0 * * * * *";
    public static final String DEFAULT_EMAIL_RETRY_ZONE = "Africa/Lagos";
    public static final String DEFAULT_EMAIL_RETRY_BATCH_SIZE = "50";
    public static final int MIN_EMAIL_RETRY_BATCH_SIZE = 1;
    public static final int MAX_EMAIL_RETRY_BATCH_SIZE = 500;
    public static final String DEFAULT_EMAIL_RETRY_MAX_BATCHES = "10";
    public static final int MIN_EMAIL_RETRY_MAX_BATCHES = 1;

    /* ---------- Messages ---------- */
    public static final String MSG_PARAMS_MISSING = "Email delivery %s has no parameters left to render";

    /**
     * Not instantiable.
     */
    private EmailConstants() {
    }
}
