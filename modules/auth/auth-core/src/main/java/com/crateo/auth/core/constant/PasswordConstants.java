package com.crateo.auth.core.constant;

/**
 * Constants for password hashing: the Argon2id parameters and limits, the encoder ID, and the messages.
 */
public final class PasswordConstants {

    /* ---------- Settings (crateo.auth.password.*) ---------- */
    /**
     * Argon2id as Keycloak ships it since 25.0, and one of OWASP's equivalent settings: 7 MiB, 5 iterations,
     * parallelism 1. Less memory per hash than OWASP's 19 MiB option, for the same resistance.
     */
    public static final String DEFAULT_PASSWORD_MEMORY_KIB = "7168";
    public static final String DEFAULT_PASSWORD_ITERATIONS = "5";
    public static final String DEFAULT_PASSWORD_PARALLELISM = "1";
    /** Zero means one hash at a time per CPU core, as Keycloak does. */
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

    /* ---------- Messages ---------- */
    /** Client-visible detail of {@code AUTH_SIGN_IN_BUSY}. */
    public static final String DETAIL_SIGN_IN_BUSY = "Sign-in is busy; try again in a moment";
    public static final String MSG_NO_HASH = "The password encoder returned no hash";
    public static final String FIELD_PASSWORD = "password";
    public static final String FIELD_PASSWORD_HASH = "passwordHash";
    public static final String FIELD_ENCODER = "encoder";
    public static final String FIELD_PROPERTIES = "properties";

    /**
     * Not instantiable.
     */
    private PasswordConstants() {
    }
}
