package com.crateo.auth.core.constant.signup;

/**
 * Constants of email verification in AuthModule: using a link, asking for a new one, and the sign-in gate for
 * unverified users. The links themselves are issued and checked by VerificationModule.
 */
public final class EmailVerificationConstants {

    /* ---------- Settings (crateo.auth.email-verification.*) ---------- */
    /** The least time between two verification emails to one address, the sign-up's first one included. */
    public static final String DEFAULT_RESEND_COOLDOWN = "60s";
    public static final long MIN_RESEND_COOLDOWN_SECONDS = 10L;
    /** The sign-in page an account-exists email links to: an absolute http(s) URL. */
    public static final String SIGN_IN_URL_REGEX = "https?://\\S+";

    /* ---------- Resend pool ---------- */
    /** Bean name of the pool that sends new verification links, named by {@code @Async}. */
    public static final String AUTH_RESEND_EXECUTOR = "authResendExecutor";
    public static final String RESEND_EXECUTOR_THREAD_PREFIX = "crateo-resend-";

    /* ---------- Idempotency ---------- */
    /**
     * Key of {@code VerificationApi.verifyEmail}: the token's SHA-256, so the same link always repeats the first
     * result, e.g. after a double click or when marking the user verified failed.
     */
    public static final String VERIFY_EMAIL_KEY_FORMAT = "email-verify:%s";

    /* ---------- Log-safe descriptions ---------- */
    public static final String VERIFY_EMAIL_REQUEST_TO_STRING = "VerifyEmailReq[token=****]";
    public static final String RESEND_VERIFICATION_REQUEST_TO_STRING_FORMAT = "ResendVerificationReq[email=%s]";

    /* ---------- Fields ---------- */
    public static final String FIELD_UNTIL_NEXT = "untilNext";
    public static final String FIELD_RESEND_AVAILABLE_AT = "resendAvailableAt";

    /**
     * Not instantiable.
     */
    private EmailVerificationConstants() {
    }
}
