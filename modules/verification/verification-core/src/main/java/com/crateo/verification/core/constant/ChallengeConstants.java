package com.crateo.verification.core.constant;

/**
 * Constants for verification challenges: the {@code verification_challenge} table and its columns, token generation,
 * the links, the idempotent operations, the cleanup job, and the settings' defaults and limits. The token-refused
 * message is in {@code VerificationApiConstants}. Columns shared with other modules' tables ({@code user_id},
 * {@code token_hash}, {@code expires_at}, {@code revoked_at}) are in {@code PersistenceConstants}.
 */
public final class ChallengeConstants {

    /* ---------- Table and columns ---------- */
    public static final String TABLE_VERIFICATION_CHALLENGE = "verification_challenge";
    public static final String COLUMN_PURPOSE = "purpose";
    public static final String COLUMN_CONSUMED_AT = "consumed_at";
    /** Who the token is for: a user, or an invite for {@code INVITE}. */
    public static final String COLUMN_SUBJECT_ID = "subject_id";
    public static final String FIELD_SUBJECT_ID = "subjectId";
    public static final String FIELD_IDEMPOTENT_REQUEST = "idempotentRequest";

    /* ---------- Messages ---------- */
    public static final String MSG_IDEMPOTENT_REQUEST_MISMATCH =
            "idempotentRequest must be set exactly when runIdempotently, but runIdempotently was %s";

    /* ---------- Masking ---------- */
    /** {@code ChallengeIssue.toString}: never the token hash. */
    public static final String CHALLENGE_ISSUE_TO_STRING_FORMAT =
            "ChallengeIssue[challengeId=%s, purpose=%s, subjectId=%s, tokenHash=****, idempotentRequest=%s]";
    /** {@code ChallengeUse.toString}: never the token. */
    public static final String CHALLENGE_USE_TO_STRING_FORMAT =
            "ChallengeUse[purpose=%s, token=****, runIdempotently=%s, idempotentRequest=%s]";

    /* ---------- Tokens ---------- */
    /** Random bytes per token: 256 bits, so guessing one is not feasible. Base64url makes them 43 characters. */
    public static final int TOKEN_BYTES = 32;
    public static final String VERIFICATION_SECURE_RANDOM = "verificationSecureRandom";

    /* ---------- Links ---------- */
    /** Every link: the page's URL, then the token in the fragment, which browsers never send to a server. */
    public static final String VERIFICATION_URL_FORMAT = "%s#token=%s";
    /** An absolute http(s) URL with no fragment of its own, since the token is appended as one. */
    public static final String LINK_BASE_URL_REGEX = "https?://[^\\s#]+";
    public static final String DEFAULT_EMAIL_VERIFICATION_TTL = "24h";
    /** Short, since the link alone lets its holder take over the account. */
    public static final String DEFAULT_PASSWORD_RESET_TTL = "15m";
    /** PRD M1: invites expire after 7 days. */
    public static final String DEFAULT_INVITE_TTL = "7d";
    public static final long MIN_TOKEN_TTL_MINUTES = 5L;

    /* ---------- Idempotent operations ---------- */
    /** {@code CommandIdempotency} operation of issuing an email-verification challenge. */
    public static final String OPERATION_START_EMAIL_VERIFICATION = "verification.start-email-verification";
    /** {@code CommandIdempotency} operation of issuing a password-reset challenge. */
    public static final String OPERATION_START_PASSWORD_RESET = "verification.start-password-reset";
    /** {@code CommandIdempotency} operation of issuing an invite challenge. */
    public static final String OPERATION_START_INVITE = "verification.start-invite";
    /** {@code CommandIdempotency} operation of using an email-verification token. */
    public static final String OPERATION_VERIFY_EMAIL = "verification.verify-email";

    /* ---------- Cleanup job ---------- */
    /** The job's name, and so its Redis lock key {@code crateo:platform:job:VERIFICATION_CLEANUP}. */
    public static final String VERIFICATION_CLEANUP_JOB_NAME = "VERIFICATION_CLEANUP";
    /** The job's one task, as its log lines name it. */
    public static final String TASK_EXPIRED_CHALLENGES = "expired challenges";
    /** {@code @DefaultValue} takes text. A quarter of an hour after the auth cleanup, so the two don't overlap. */
    public static final String DEFAULT_VERIFICATION_CLEANUP_CRON = "0 45 3 * * *";
    /** How long a challenge is kept after it expires, for support questions about a link. */
    public static final String DEFAULT_CHALLENGE_RETENTION = "7d";

    /**
     * Not instantiable.
     */
    private ChallengeConstants() {
    }
}
