package com.crateo.platform.security;

/**
 * Constants for {@code platform-security}. Shared contract constants live in
 * {@code com.crateo.platform.contracts.Constants}; this class holds only what the security layer needs.
 */
public final class SecurityConstants {

    /* ---------- Problem details (client-visible, fixed text) ---------- */
    public static final String DETAIL_UNAUTHENTICATED = "Sign in to continue";
    public static final String DETAIL_FORBIDDEN = "You do not have permission to do this";

    /* ---------- Settings (crateo.security.*) ---------- */
    public static final String SECURITY_PROPERTIES_PREFIX = "crateo.security";
    /** {@code @DefaultValue} takes text, so the defaults are kept as strings. */
    public static final String DEFAULT_CLOCK_SKEW = "15s";
    public static final String DEFAULT_JWK_SET_TIMEOUT = "5s";
    /** Largest JWKS accepted; a real one is a few KB, so this only stops a runaway response. */
    public static final int JWK_SET_SIZE_LIMIT_BYTES = 51_200;
    public static final String DEFAULT_REVOCATION_ENABLED = "true";
    public static final String DEFAULT_REVOCATION_TIMEOUT = "250ms";

    /* ---------- Routes ---------- */
    /** Every module's REST routes (AGENTS.md rule 12); anything outside them and the public paths is refused. */
    public static final String API_PATHS = "/api/v1/**";

    /* ---------- Access token (design doc §8) ---------- */
    /** Business ID claim. */
    public static final String CLAIM_BUSINESS_ID = "bid";
    /** Role per location claim, e.g. {@code {"*":"OWNER"}}. */
    public static final String CLAIM_ACL = "acl";
    /** Authorization version claim, compared with the version AuthModule keeps in Redis. */
    public static final String CLAIM_AUTH_VERSION = "av";
    /** {@code acl} key meaning every location of the business. */
    public static final String ALL_LOCATIONS = "*";
    public static final long MIN_AUTH_VERSION = 0L;
    public static final int MIN_ACL_ENTRIES = 1;
    /** Value of the {@code WWW-Authenticate} header on a {@code 401}; no error details, so nothing leaks. */
    public static final String BEARER_CHALLENGE = "Bearer";
    /** Reasons for rejected tokens, for logs only: the client is told just {@code DETAIL_UNAUTHENTICATED}. */
    public static final String MSG_INVALID_CLAIMS = "Access token claims are missing or malformed";
    public static final String MSG_TOKEN_REVOKED = "Access token was issued before the user's access changed";
    public static final String MSG_MISSING_CLAIM = "Access token has no %s claim";
    public static final String MSG_MALFORMED_CLAIM = "Access token has a malformed %s claim";

    /* ---------- Revocation (design doc §8) ---------- */
    /** AuthModule's Redis key for a user's current authorization version; AuthModule bumps it, this layer reads it. */
    public static final String AUTH_VERSION_KEY_FORMAT = "crateo:auth:av:%s";
    /** Shortest Redis wait allowed; a zero wait would time out every read and silently turn revocation off. */
    public static final long MIN_REVOCATION_TIMEOUT_MILLIS = 1L;
    public static final String MSG_REVOCATION_TIMEOUT = "Redis did not answer within %s";

    /* ---------- Authorization ---------- */
    /** Name of the permission-check bean, as {@code @PreAuthorize} expressions call it: {@code @authz.can(...)}. */
    public static final String AUTHZ_BEAN = "authz";

    /* ---------- CORS ---------- */
    public static final String CORS_PATHS = "/**";
    public static final String HEADER_IDEMPOTENCY_KEY = "Idempotency-Key";
    /** Names the calling app; {@code web} makes AuthModule keep the refresh token in an {@code HttpOnly} cookie. */
    public static final String HEADER_CRATEO_CLIENT = "X-Crateo-Client";
    public static final long CORS_MAX_AGE_SECONDS = 3600L;

    /* ---------- Logging context ---------- */
    public static final String MDC_BUSINESS_ID = "business_id";
    public static final String MDC_USER_ID = "user_id";

    /* ---------- Beans ---------- */
    /** Spring MVC's composite exception resolver, used to report filter-chain failures like controller ones. */
    public static final String HANDLER_EXCEPTION_RESOLVER = "handlerExceptionResolver";

    /* ---------- Guard field names ---------- */
    public static final String FIELD_JWT = "jwt";
    public static final String FIELD_PRINCIPAL = "principal";
    public static final String FIELD_USER_ID = "userId";
    public static final String FIELD_TENANT = "tenant";
    public static final String FIELD_ACL = "acl";
    public static final String FIELD_AUTH_VERSION = "authVersion";
    public static final String FIELD_REDIS = "redis";
    public static final String FIELD_TIMEOUT = "timeout";
    public static final String FIELD_PERMISSION = "permission";
    public static final String FIELD_ROLE = "role";
    public static final String FIELD_LOCATION_IDS = "locationIds";
    public static final String FIELD_PUBLIC_PATHS = "publicPaths";
    public static final String FIELD_HEADER_RESOLVER = "headerResolver";
    public static final String FIELD_EXCEPTION_RESOLVER = "exceptionResolver";
    public static final String FIELD_AUTH_VERSION_CHECK = "authVersionCheck";
    public static final String FIELD_ISSUER = "issuer";
    public static final String FIELD_AUDIENCE = "audience";
    public static final String FIELD_CLOCK_SKEW = "clockSkew";
    public static final String FIELD_CLOCK = "clock";

    /**
     * Not instantiable.
     */
    private SecurityConstants() {
    }
}
