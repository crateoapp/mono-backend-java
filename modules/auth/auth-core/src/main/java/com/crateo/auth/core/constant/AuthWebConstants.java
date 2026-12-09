package com.crateo.auth.core.constant;

/**
 * Constants for the auth REST API: the refresh cookie, the client header value, and response caching. Route paths
 * are not here: controllers write them on their mappings.
 *
 * <p>The default refresh-cookie path is hardcoded on purpose (Sonar {@code S1075}): it is the public auth route
 * prefix, fixed by AGENTS.md rule 12 ({@code /api/v1/<module>/**}), not a per-environment setting.
 */
@SuppressWarnings("java:S1075")
public final class AuthWebConstants {

    /* ---------- Refresh cookie (web app only) ---------- */
    public static final String DEFAULT_REFRESH_COOKIE_NAME = "crateo_refresh";
    /**
     * Where the browser sends the refresh cookie: the public auth routes, so it reaches refresh and sign-out and no
     * other API. Must stay the prefix of {@code AuthController}'s mapping.
     */
    public static final String DEFAULT_REFRESH_COOKIE_PATH = "/api/v1/auth/public";
    public static final String DEFAULT_REFRESH_COOKIE_SECURE = "true";
    public static final String SAME_SITE_STRICT = "Strict";
    /** {@code X-Crateo-Client} value of the web app, which gets its refresh token in the cookie, not the body. */
    public static final String CLIENT_WEB = "web";

    /* ---------- Limits and caching ---------- */
    /** Longest selection token accepted; a real one is well under 1 KB. */
    public static final int MAX_SELECTION_TOKEN_LENGTH = 4096;
    /** How long clients may cache the JWKS; short, so a rotated key is picked up quickly. */
    public static final long JWKS_CACHE_SECONDS = 300L;

    /* ---------- toString of DTOs: never a password, token or full email ---------- */
    /** Takes the email masked by {@code Emails.mask}. */
    public static final String SIGN_IN_REQUEST_TO_STRING_FORMAT = "SignInReq[email=%s, password=****]";
    public static final String SELECT_BUSINESS_REQUEST_TO_STRING_FORMAT =
            "SelectBusinessReq[selectionToken=****, businessId=%s]";
    public static final String REFRESH_REQUEST_TO_STRING = "RefreshReq[refreshToken=****]";
    public static final String TOKEN_RESPONSE_TO_STRING_FORMAT =
            "TokenRes[businessId=%s, accessToken=****, accessTokenExpiresAt=%s, refreshToken=****, "
                    + "refreshTokenExpiresAt=%s]";
    public static final String SELECTION_RESPONSE_TO_STRING_FORMAT =
            "SelectionRes[selectionToken=****, expiresAt=%s, businessIds=%s]";

    /**
     * Not instantiable.
     */
    private AuthWebConstants() {
    }
}
