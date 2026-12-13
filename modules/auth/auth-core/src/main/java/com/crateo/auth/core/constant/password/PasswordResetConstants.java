package com.crateo.auth.core.constant.password;

/**
 * Constants of password reset in AuthModule: asking for a link and choosing a new password with it. The links
 * themselves are issued and checked by VerificationModule.
 */
public final class PasswordResetConstants {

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
