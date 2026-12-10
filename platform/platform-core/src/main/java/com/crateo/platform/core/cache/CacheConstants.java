package com.crateo.platform.core.cache;

/**
 * Constants for {@code CachingTemplateService}: the TTL and timeout floors, the key prefix every pattern removal must
 * stay under, the SCAN batch size, and the operation names and messages its logs use.
 */
public final class CacheConstants {

    /* ---------- Limits ---------- */
    /** The shortest TTL accepted; a shorter-lived value would rarely be read before it expires. */
    public static final long MIN_CACHE_TTL_SECONDS = 5L;
    /** The shortest per-call timeout accepted; a shorter one would turn most calls into misses. */
    public static final long MIN_CACHE_TIMEOUT_MILLIS = 20L;

    /* ---------- Keys and scanning ---------- */
    /**
     * Every Crateo key starts with this ({@code crateo:<module>:...}); {@code removeByPattern} refuses any other
     * pattern, so a stray {@code *} can never wipe keys outside the application's namespace.
     */
    public static final String CACHE_KEY_PREFIX = "crateo:";
    /** Keys asked for per {@code SCAN} step and unlinked per {@code UNLINK} call. */
    public static final int CACHE_SCAN_BATCH_SIZE = 500;
    /** The count {@code removeByPattern} starts from, and reports when nothing matched. */
    public static final long NO_KEYS_REMOVED = 0L;

    /* ---------- Operation names, for logs ---------- */
    public static final String OP_SET = "set";
    public static final String OP_GET = "get";
    public static final String OP_REMOVE = "remove";
    public static final String OP_REMOVE_BY_PATTERN = "removeByPattern";

    /* ---------- Messages (String.format) ---------- */
    public static final String MSG_CACHE_TIMEOUT = "Redis did not answer within %s";

    /**
     * Not instantiable.
     */
    private CacheConstants() {
    }
}
