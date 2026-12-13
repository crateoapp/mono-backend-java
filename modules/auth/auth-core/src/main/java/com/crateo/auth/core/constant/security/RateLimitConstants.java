package com.crateo.auth.core.constant.security;

/**
 * Constants for rate limiting (per IP, per email and per business): the settings' defaults and limits, the Redis keys,
 * and the messages.
 */
public final class RateLimitConstants {

    /* ---------- Settings (crateo.auth.rate-limit.*) ---------- */
    /** Requests one IP may make in a burst, per scope. */
    public static final String DEFAULT_IP_CAPACITY = "20";
    /** Time for an empty IP bucket to refill completely. */
    public static final String DEFAULT_IP_REFILL_PERIOD = "1m";
    /** Failed sign-ins per email before it is locked. */
    public static final String DEFAULT_MAX_FAILURES = "5";
    /** Time for a locked email's failure bucket to refill completely: one more attempt every 3 minutes by default. */
    public static final String DEFAULT_LOCKOUT = "15m";
    /** How long one rate-limit call waits for Redis before the request goes ahead without the check. */
    public static final String DEFAULT_RATE_LIMIT_REDIS_TIMEOUT = "500ms";
    /** Invites one business may send in a burst. */
    public static final String DEFAULT_INVITE_CAPACITY = "30";
    /** Time for a business's empty invite bucket to refill completely. */
    public static final String DEFAULT_INVITE_REFILL_PERIOD = "1h";
    public static final int MIN_IP_CAPACITY = 1;
    public static final int MIN_INVITE_CAPACITY = 1;
    public static final int MIN_MAX_FAILURES = 1;
    public static final long MIN_RATE_LIMIT_PERIOD_SECONDS = 1L;
    public static final long MIN_RATE_LIMIT_REDIS_TIMEOUT_MILLIS = 1L;

    /* ---------- Redis keys (design doc §5: crateo:auth:rl:*) ---------- */
    /**
     * Bucket per scope and client: an IPv4 address, or an IPv6 /64 network, e.g.
     * {@code crateo:auth:rl:SIGN_IN:ip:203.0.113.7} or {@code crateo:auth:rl:SIGN_IN:ip:20010db8000000a1::/64}.
     */
    public static final String IP_BUCKET_KEY_FORMAT = "crateo:auth:rl:%s:ip:%s";
    /** Bucket per scope and business, e.g. {@code crateo:auth:rl:INVITE:business:<businessId>}. */
    public static final String BUSINESS_BUCKET_KEY_FORMAT = "crateo:auth:rl:%s:business:%s";
    /** Failure bucket per email, keyed by the email's SHA-256 so no address sits in Redis. */
    public static final String FAILURES_KEY_FORMAT = "crateo:auth:rl:fail:%s";
    /** Verification-email cooldown per email, keyed by the email's SHA-256 so no address sits in Redis. */
    public static final String RESEND_KEY_FORMAT = "crateo:auth:rl:resend:%s";
    /** Verification emails per cooldown: one. */
    public static final int RESEND_CAPACITY = 1;
    /** Tokens one request or one sign-in attempt takes from its bucket. */
    public static final long ONE_TOKEN = 1L;
    /** {@code RedisClient}'s method that closes it, called when the context shuts down. */
    public static final String REDIS_CLIENT_SHUTDOWN = "shutdown";

    /* ---------- Client addresses ---------- */
    /** Only IPv6 addresses contain it, so text with it is never looked up in DNS. */
    public static final String IPV6_SEPARATOR = ":";
    /**
     * Bytes of an IPv6 address that name its /64 network. One subscriber usually gets a whole /64, so limiting per
     * address would let a client rotate through billions of them.
     */
    public static final int IPV6_NETWORK_BYTES = 8;
    /** Rate-limit key of an IPv6 /64 network: its first 8 bytes in hex. */
    public static final String IPV6_NETWORK_KEY_FORMAT = "%s::/64";

    /* ---------- Messages ---------- */
    /** Client-visible detail of {@code COMMON_RATE_LIMITED}, the same for a busy IP and a locked email. */
    public static final String DETAIL_TOO_MANY_ATTEMPTS = "Too many attempts; try again later";
    /** Startup failure when {@code spring.data.redis} names Sentinel, Cluster or master/replica nodes. */
    public static final String MSG_REDIS_TOPOLOGY_UNSUPPORTED = "Sign-in rate limits need a standalone (or primary) "
            + "Redis endpoint, but spring.data.redis configures Sentinel, Cluster or master/replica nodes";
    /** Startup failure when the Redis connection details give no standalone endpoint. */
    public static final String MSG_STANDALONE_REDIS_REQUIRED =
            "Sign-in rate limits need a standalone (or primary) Redis endpoint, but none is configured";
    public static final String FIELD_CLIENT_IP = "clientIp";

    /**
     * Not instantiable.
     */
    private RateLimitConstants() {
    }
}
