package com.crateo.auth.core.constant;

/**
 * Constants for the auth REST API: its routes, the refresh cookie, the client header value, and response caching.
 */
public final class AuthWebConstants {

    /* ---------- Routes (all open without a token: crateo.security.public-paths) ---------- */
    public static final String AUTH_PUBLIC_PATH = "/api/v1/auth/public";
    public static final String SIGN_IN_PATH = "/sign-in";
    public static final String SELECT_BUSINESS_PATH = "/sign-in/business";
    public static final String REFRESH_PATH = "/token/refresh";
    public static final String SIGN_OUT_PATH = "/sign-out";
    /** Where {@code crateo.security.jwt.jwk-set-uri} points (design doc §8). */
    public static final String JWKS_PATH = "/.well-known/jwks.json";

    /* ---------- Refresh cookie (web app only) ---------- */
    public static final String DEFAULT_REFRESH_COOKIE_NAME = "crateo_refresh";
    public static final String DEFAULT_REFRESH_COOKIE_SECURE = "true";
    public static final String SAME_SITE_STRICT = "Strict";
    /** {@code X-Crateo-Client} value of the web app, which gets its refresh token in the cookie, not the body. */
    public static final String CLIENT_WEB = "web";

    /* ---------- Limits and caching ---------- */
    /** Longest selection token accepted; a real one is well under 1 KB. */
    public static final int MAX_SELECTION_TOKEN_LENGTH = 4096;
    /** How long clients may cache the JWKS; short, so a rotated key is picked up quickly. */
    public static final long JWKS_CACHE_SECONDS = 300L;

    /* ---------- toString of DTOs: never a password, token or email ---------- */
    public static final String SIGN_IN_REQUEST_TO_STRING = "SignInReq[email=****, password=****]";
    public static final String SELECT_BUSINESS_REQUEST_TO_STRING_FORMAT =
            "SelectBusinessReq[selectionToken=****, businessId=%s]";
    public static final String REFRESH_REQUEST_TO_STRING = "RefreshReq[refreshToken=****]";
    public static final String TOKEN_RESPONSE_TO_STRING_FORMAT =
            "TokenRes[businessId=%s, accessToken=****, accessTokenExpiresAt=%s, refreshToken=****, "
                    + "refreshTokenExpiresAt=%s]";
    public static final String SELECTION_RESPONSE_TO_STRING_FORMAT =
            "SelectionRes[selectionToken=****, expiresAt=%s, businessIds=%s]";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_REQUEST = "request";
    public static final String FIELD_REFRESH = "refresh";
    public static final String FIELD_CLOCK = "clock";
    public static final String FIELD_PROPERTIES = "properties";

    /**
     * Not instantiable.
     */
    private AuthWebConstants() {
    }
}
