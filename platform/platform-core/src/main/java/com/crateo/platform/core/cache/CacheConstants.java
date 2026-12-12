package com.crateo.platform.core.cache;

import java.util.regex.Pattern;

/**
 * Constants for {@code CachingTemplateService} and {@code GenerationalCachingTemplateService}: the TTL and timeout
 * floors, the key prefix and key regexes, the SCAN batch size, the generation counter and its Lua scripts, the
 * monotonic counter's script, and the operation names and messages their logs use.
 */
public final class CacheConstants {

    /* ---------- Limits ---------- */
    /** The shortest TTL accepted; a shorter-lived value would rarely be read before it expires. */
    public static final long MIN_CACHE_TTL_SECONDS = 5L;
    /** The shortest per-call timeout accepted; a shorter one would turn most calls into misses. */
    public static final long MIN_CACHE_TIMEOUT_MILLIS = 20L;

    /* ---------- Keys and scanning ---------- */
    /**
     * Every Crateo key starts with this ({@code crateo:<module>:...}); {@code CachingTemplateService} refuses any other
     * key or pattern, so a stray {@code *} can never wipe keys outside the application's namespace.
     */
    public static final String CACHE_KEY_PREFIX = "crateo:";
    /**
     * The segment after the module that marks a generational key ({@code crateo:<module>:cache:...}, the design doc's
     * read-through cache prefix). Generational keys and their counters belong to the generation-aware methods only;
     * the plain ones refuse them.
     */
    public static final String GENERATIONAL_SEGMENT = "cache";
    /** The last segment of every generation counter's key ({@code <key>:gen}). */
    public static final String GENERATION_COUNTER_SEGMENT = "gen";
    /** Lookahead: no {@code GENERATIONAL_SEGMENT} segment anywhere after this point. */
    private static final String NO_GENERATIONAL_SEGMENT = "(?!(?:.*:)?" + GENERATIONAL_SEGMENT + "(?::|$))";
    /** Lookahead: no Redis glob character ({@code * ? [ ]}) anywhere after this point. */
    private static final String NO_GLOB = "(?!.*[*?\\[\\]])";
    /**
     * What every key given to {@code get}, {@code set} and {@code remove} must match: the prefix, no
     * {@code GENERATIONAL_SEGMENT} segment, and no glob character, since only {@code removeByPattern} takes a glob.
     */
    public static final String CACHE_KEY_REGEX = "^" + NO_GLOB + CACHE_KEY_PREFIX + NO_GENERATIONAL_SEGMENT + ".*";
    /**
     * What every pattern given to {@code removeByPattern} must match: the prefix and no {@code GENERATIONAL_SEGMENT}
     * segment; glob characters allowed.
     */
    public static final String CACHE_PATTERN_REGEX = "^" + CACHE_KEY_PREFIX + NO_GENERATIONAL_SEGMENT + ".*";
    /**
     * {@code CACHE_PATTERN_REGEX}, compiled once for {@code removeByPattern}, which skips every scanned key failing
     * it: generational keys and their counters.
     */
    public static final Pattern REMOVABLE_KEY_PATTERN = Pattern.compile(CACHE_PATTERN_REGEX);
    /**
     * What every {@code GenerationalKey} must match: {@code crateo:<module>:cache:<key>}, with no glob character and
     * {@code <key>}'s last segment not {@code GENERATION_COUNTER_SEGMENT}, so no key can be another key's counter.
     */
    public static final String GENERATIONAL_KEY_REGEX = "^" + NO_GLOB + CACHE_KEY_PREFIX + "[^:]+:"
            + GENERATIONAL_SEGMENT + ":(?!(?:.*:)?" + GENERATION_COUNTER_SEGMENT + "$).+";
    /** {@code GENERATIONAL_KEY_REGEX}, compiled once for {@code GenerationalKey}'s check. */
    public static final Pattern GENERATIONAL_KEY_PATTERN = Pattern.compile(GENERATIONAL_KEY_REGEX);
    /** Builds a full key: the prefix, then the caller's key ({@code String.format}). */
    public static final String CACHE_KEY_FORMAT = "%s%s";
    /** Builds a generational key: the prefix, the module, {@code GENERATIONAL_SEGMENT}, the key. */
    public static final String GENERATIONAL_KEY_FORMAT = "%s%s:%s:%s";
    /** Keys asked for per {@code SCAN} step and unlinked per {@code UNLINK} call. */
    public static final int CACHE_SCAN_BATCH_SIZE = 500;
    /** The count {@code removeByPattern} starts from, and reports when nothing matched. */
    public static final long NO_KEYS_REMOVED = 0L;

    /* ---------- Generations ---------- */
    /** The generation counter's key: the value's key plus this suffix ({@code String.format}). */
    public static final String CACHE_GENERATION_KEY_FORMAT = "%s:" + GENERATION_COUNTER_SEGMENT;
    /** The generation of a key whose counter doesn't exist: never invalidated, or the counter expired. */
    public static final long NO_GENERATION = 0L;
    /** Where the value sits in the {@code MGET} reply of {@code getWithGeneration}. */
    public static final int VALUE_INDEX = 0;
    /** Where the generation sits in the {@code MGET} reply of {@code getWithGeneration}. */
    public static final int GENERATION_INDEX = 1;
    /** What {@code SET_IF_GENERATION_SCRIPT} returns when it stored the value. */
    public static final long SCRIPT_APPLIED = 1L;
    /**
     * Stores {@code ARGV[2]} under {@code KEYS[1]} for {@code ARGV[3]} milliseconds, only while the counter
     * {@code KEYS[2]} still holds {@code ARGV[1]} (absent counts as {@code 0}). Atomic: no invalidation can land
     * between the check and the write.
     */
    public static final String SET_IF_GENERATION_SCRIPT = """
            local generation = redis.call('GET', KEYS[2]) or '0'
            if generation ~= ARGV[1] then
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
            return 1
            """;
    /**
     * Bumps the counter {@code KEYS[2]}, keeps it for {@code ARGV[1]} milliseconds, and unlinks the value
     * {@code KEYS[1]}, atomically, so every read that started before is refused when it writes back.
     */
    public static final String INVALIDATE_SCRIPT = """
            redis.call('INCR', KEYS[2])
            redis.call('PEXPIRE', KEYS[2], ARGV[1])
            redis.call('UNLINK', KEYS[1])
            return 1
            """;

    /* ---------- Monotonic counters ---------- */
    /**
     * Stores the number {@code ARGV[1]} under {@code KEYS[1]} for {@code ARGV[2]} milliseconds, unless {@code KEYS[1]}
     * already holds a number at least as large, which is then kept with its own TTL. An absent key, or one that isn't
     * a number, is overwritten. Atomic, so a lower value arriving last can never replace a higher one. Returns
     * {@code SCRIPT_APPLIED} when it stored the value, {@code 0} when it kept the current one.
     */
    public static final String SET_IF_GREATER_SCRIPT = """
            local current = tonumber(redis.call('GET', KEYS[1]))
            if current and current >= tonumber(ARGV[1]) then
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
            return 1
            """;

    /* ---------- Operation names, for logs ---------- */
    public static final String OP_SET = "SET";
    public static final String OP_GET = "GET";
    public static final String OP_REMOVE = "REMOVE";
    public static final String OP_REMOVE_BY_PATTERN = "REMOVE_BY_PATTERN";
    public static final String OP_GET_WITH_GENERATION = "GET_WITH_GENERATION";
    public static final String OP_SET_IF_GENERATION = "SET_IF_GENERATION";
    public static final String OP_INVALIDATE = "INVALIDATE";
    public static final String OP_SET_IF_GREATER = "SET_IF_GREATER";

    /* ---------- Field names, for Guards ---------- */
    public static final String FIELD_VALUE = "value";
    public static final String FIELD_KEY = "key";
    public static final String FIELD_GENERATION = "generation";

    /* ---------- Messages (String.format) ---------- */
    public static final String MSG_CACHE_TIMEOUT = "Redis did not answer within %s";

    /**
     * Not instantiable.
     */
    private CacheConstants() {
    }
}
