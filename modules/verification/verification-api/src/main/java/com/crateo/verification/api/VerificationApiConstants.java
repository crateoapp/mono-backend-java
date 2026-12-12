package com.crateo.verification.api;

/**
 * Constants of VerificationModule's public contract: its error module, the limits on tokens and names, field names,
 * and the masked {@code toString} formats of the records that carry a secret or personal data.
 */
public final class VerificationApiConstants {

    /** Module prefix of VerificationModule's error codes, e.g. {@code VERIFICATION_TOKEN_INVALID}. */
    public static final String VERIFICATION_ERROR_MODULE = "VERIFICATION";

    /* ---------- Limits ---------- */
    /**
     * Longest token accepted. Issued tokens are 43 characters (32 random bytes, base64url); anything much longer is
     * refused before it is hashed.
     */
    public static final int MAX_TOKEN_LENGTH = 128;
    /** Longest first name accepted for the email's greeting. */
    public static final int MAX_FIRST_NAME_LENGTH = 100;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_TOKEN = "token";
    public static final String FIELD_PURPOSE = "purpose";
    public static final String FIELD_FIRST_NAME = "firstName";
    public static final String FIELD_CHALLENGE_ID = "challengeId";
    public static final String FIELD_INVITE_ID = "inviteId";
    public static final String FIELD_INVITER_NAME = "inviterName";

    /* ---------- Messages ---------- */
    public static final String MSG_TOKEN_CHECK_INCONSISTENT =
            "expiresAt must be set exactly when the token is valid, but valid was %s";
    public static final String MSG_INVITE_CHECK_INCONSISTENT =
            "inviteId and expiresAt must be set exactly when the token is valid, but valid was %s";

    /* ---------- Masking ---------- */
    /** {@code StartEmailVerificationCommand.toString}: never the email address or the name. */
    public static final String START_EMAIL_VERIFICATION_COMMAND_TO_STRING_FORMAT =
            "StartEmailVerificationCommand[idempotencyKey=%s, userId=%s]";
    /** {@code VerifyEmailCommand.toString}: never the token. */
    public static final String VERIFY_EMAIL_COMMAND_TO_STRING_FORMAT =
            "VerifyEmailCommand[idempotencyKey=%s, token=****]";
    /** {@code StartPasswordResetCommand.toString}: never the email address or the name. */
    public static final String START_PASSWORD_RESET_COMMAND_TO_STRING_FORMAT =
            "StartPasswordResetCommand[idempotencyKey=%s, userId=%s]";
    /** {@code UsePasswordResetCommand.toString}: never the token. */
    public static final String USE_PASSWORD_RESET_COMMAND_TO_STRING = "UsePasswordResetCommand[token=****]";
    /** {@code StartInviteCommand.toString}: never the email address or the names. */
    public static final String START_INVITE_COMMAND_TO_STRING_FORMAT =
            "StartInviteCommand[idempotencyKey=%s, inviteId=%s]";
    /** {@code UseInviteCommand.toString}: never the token. */
    public static final String USE_INVITE_COMMAND_TO_STRING = "UseInviteCommand[token=****]";
    /** {@code TokenCheckQuery.toString}: never the token. */
    public static final String TOKEN_CHECK_QUERY_TO_STRING_FORMAT = "TokenCheckQuery[purpose=%s, token=****]";
    /** {@code InviteCheckQuery.toString}: never the token. */
    public static final String INVITE_CHECK_QUERY_TO_STRING = "InviteCheckQuery[token=****]";

    /**
     * Not instantiable.
     */
    private VerificationApiConstants() {
    }
}
