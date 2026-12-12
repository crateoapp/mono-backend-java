package com.crateo.auth.core.constant;

/**
 * Constants of password reset in AuthModule: asking for a link and choosing a new password with it. The links
 * themselves are issued and checked by VerificationModule.
 */
public final class PasswordResetConstants {

    /* ---------- Revocation ---------- */
    /**
     * How long the reset waits for Redis to store the user's new authorization version. When Redis is slower, the
     * user's existing access tokens stay usable until they expire, as when Redis is down.
     */
    public static final long AUTH_VERSION_WRITE_TIMEOUT_MILLIS = 500L;

    /* ---------- Log-safe descriptions ---------- */
    /** Not a credential: Sonar's {@code S2068} flags it for the word in its name only. */
    @SuppressWarnings("java:S2068")
    public static final String PASSWORD_RESET_REQUEST_TO_STRING_FORMAT = "PasswordResetReq[email=%s]";
    /** Not a credential: Sonar's {@code S2068} flags it for the word in its name only. */
    @SuppressWarnings("java:S2068")
    public static final String CONFIRM_PASSWORD_RESET_REQUEST_TO_STRING =
            "ConfirmPasswordResetReq[token=****, newPassword=****]";
    /** Not a credential: Sonar's {@code S2068} flags it for the word in its name only. */
    @SuppressWarnings("java:S2068")
    public static final String PASSWORD_CHANGE_TO_STRING_FORMAT = "PasswordChange[email=%s, authVersion=%d]";

    /* ---------- Messages ---------- */
    /** The link's user has no {@code app_user} row; users are never deleted, so this is a bug. */
    public static final String MSG_RESET_USER_MISSING = "User %s of a password-reset link has no account";

    /**
     * Not instantiable.
     */
    private PasswordResetConstants() {
    }
}
