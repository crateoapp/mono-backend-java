package com.crateo.auth.core.constant.password;

/**
 * Constants for password hashing: the Argon2id parameters and limits, the encoder ID, and the messages.
 */
public final class PasswordConstants {

    /* ---------- Settings (crateo.auth.password.*) ---------- */
    /**
     * Argon2id at one of OWASP's equivalent settings: 7 MiB, 5 iterations, parallelism 1. Less memory per hash
     * than OWASP's 19 MiB option, for the same resistance.
     */
    public static final String DEFAULT_PASSWORD_MEMORY_KIB = "7168";
    public static final String DEFAULT_PASSWORD_ITERATIONS = "5";
    public static final String DEFAULT_PASSWORD_PARALLELISM = "1";
    /** Zero means one hash at a time per CPU core. */
    public static final String DEFAULT_PASSWORD_MAX_CONCURRENT = "0";
    /** How long a sign-in waits for a hashing slot before it gets {@code AUTH_SIGN_IN_BUSY}. */
    public static final String DEFAULT_PASSWORD_MAX_WAIT = "2s";
    /** Never weaker than OWASP's least-memory Argon2id setting. */
    public static final int MIN_PASSWORD_MEMORY_KIB = 7168;
    public static final int MIN_PASSWORD_ITERATIONS = 1;
    public static final int MIN_PASSWORD_PARALLELISM = 1;
    public static final int MIN_PASSWORD_MAX_CONCURRENT = 0;
    public static final int USE_CPU_COUNT = 0;

    /* ---------- Encoding ---------- */
    public static final int SALT_BYTES = 16;
    public static final int HASH_BYTES = 32;
    /** The {@code DelegatingPasswordEncoder} ID; stored hashes start with {@code {argon2}}. */
    public static final String ARGON2_ENCODER_ID = "argon2";
    /** Longest password accepted, so one request can't make the server hash megabytes. */
    public static final int MAX_PASSWORD_LENGTH = 128;
    /** Shortest password a new account may choose. */
    public static final int MIN_PASSWORD_LENGTH = 8;
    /**
     * A new password's character rule: at least one uppercase letter ({@code A-Z}) and at least one digit; the length
     * is checked separately. {@code (?s)} lets any character, line breaks included, fill the rest, and the possessive
     * quantifiers ({@code *+}) stop backtracking, so a long input can't stall the match. Not a credential: Sonar's
     * {@code S2068} flags it for the word in its name only.
     */
    @SuppressWarnings("java:S2068")
    public static final String NEW_PASSWORD_REGEX = "(?s)(?=[^A-Z]*+[A-Z])(?=\\D*+\\d).*+";
    /**
     * Client-visible message when a new password breaks {@code NEW_PASSWORD_REGEX}; never echoes the pattern. Not a
     * credential: Sonar's {@code S2068} flags it for the word in its name only.
     */
    @SuppressWarnings("java:S2068")
    public static final String MSG_NEW_PASSWORD_RULE = "must contain at least one uppercase letter and one digit";

    /* ---------- Field names used in validation messages ---------- */
    /** Not a credential: Sonar's {@code S2068} flags it for the word in its name only. */
    @SuppressWarnings("java:S2068")
    public static final String FIELD_PASSWORD = "password";

    /* ---------- Messages ---------- */
    /** Client-visible detail of {@code AUTH_SIGN_IN_BUSY}. */
    public static final String DETAIL_SIGN_IN_BUSY = "Sign-in is busy; try again in a moment";
    public static final String MSG_NO_HASH = "The password encoder returned no hash";

    /**
     * Not instantiable.
     */
    private PasswordConstants() {
    }
}
