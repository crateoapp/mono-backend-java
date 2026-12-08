package com.crateo.auth.core.constant;

import java.util.regex.Pattern;

/**
 * Constants for tokens: the token settings' defaults and limits, the signing keys, the refresh-token table and its
 * queries, and the token messages and field names.
 */
public final class TokenConstants {

    /* ---------- Settings (crateo.auth.tokens.*, crateo.auth.keys.*) ---------- */
    /** {@code @DefaultValue} takes text, so the defaults are kept as strings. Design doc §8: 15 minutes. */
    public static final String DEFAULT_ACCESS_TOKEN_TTL = "15m";
    /** Design doc §8: 30 days, rotated on every use. */
    public static final String DEFAULT_REFRESH_TOKEN_TTL = "30d";
    /** How long a user with several businesses has to pick one after signing in. */
    public static final String DEFAULT_SELECTION_TOKEN_TTL = "5m";
    /** A refresh token reused this soon after its rotation is a client retry, not theft: refused, family kept. */
    public static final String DEFAULT_REFRESH_REUSE_GRACE = "10s";
    /** Audience of selection tokens; differs from the API's, so one can never pass as an access token. */
    public static final String DEFAULT_SELECTION_AUDIENCE = "crateo-business-selection";
    public static final String DEFAULT_EPHEMERAL_KEY = "false";
    public static final long MIN_TOKEN_TTL_SECONDS = 1L;

    /* ---------- Signing keys ---------- */
    public static final String RSA_ALGORITHM = "RSA";
    /** Smallest RSA key accepted for RS256 (NIST SP 800-57 minimum through 2030). */
    public static final int MIN_RSA_KEY_BITS = 2048;
    /** PEM armour and whitespace, including the literal {@code \n} an environment variable may carry. */
    public static final Pattern PEM_ARMOR = Pattern.compile("-----(?:BEGIN|END) PRIVATE KEY-----|\\\\n|\\s");
    public static final String EPHEMERAL_KEY_ID_FORMAT = "ephemeral-%s";
    public static final String EMPTY = "";
    /** {@code SigningKey.toString} format: the key ID, never the key. */
    public static final String SIGNING_KEY_TO_STRING_FORMAT = "SigningKey[id=%s, privateKey=****]";

    /* ---------- Access and selection tokens ---------- */
    public static final String TOKEN_TYPE_BEARER = "Bearer";
    /** {@code IssuedToken.toString} format: the expiry, never the token. */
    public static final String ISSUED_TOKEN_TO_STRING_FORMAT = "IssuedToken[value=****, expiresAt=%s]";

    /* ---------- Refresh tokens ---------- */
    /** 256 random bits: guessing is hopeless, so a plain SHA-256 of the token is enough to store. */
    public static final int REFRESH_TOKEN_BYTES = 32;
    /** Longest refresh token accepted; a real one is 43 characters (base64url of 32 bytes). */
    public static final int MAX_REFRESH_TOKEN_LENGTH = 64;
    public static final int TOKEN_HASH_BYTES = 32;
    public static final String TABLE_REFRESH_TOKEN = "refresh_token";
    public static final String COLUMN_FAMILY_ID = "family_id";
    public static final String COLUMN_TOKEN_HASH = "token_hash";
    public static final String COLUMN_EXPIRES_AT = "expires_at";
    public static final String COLUMN_ROTATED_AT = "rotated_at";
    public static final String COLUMN_REVOKED_AT = "revoked_at";
    public static final String PARAM_FAMILY_ID = "familyId";
    public static final String PARAM_NOW = "now";
    public static final String PARAM_CUTOFF = "cutoff";
    public static final String PARAM_LIMIT = "limit";
    public static final String QUERY_REVOKE_FAMILY = "update RefreshToken t set t.revokedAt = :" + PARAM_NOW
            + " where t.familyId = :" + PARAM_FAMILY_ID + " and t.revokedAt is null";
    /** Oldest first along {@code ix_refresh_token_expires}; an expired token can never be used again. */
    public static final String SQL_DELETE_EXPIRED_REFRESH_TOKENS = "DELETE FROM refresh_token WHERE expires_at < :"
            + PARAM_CUTOFF + " ORDER BY expires_at LIMIT :" + PARAM_LIMIT;

    /* ---------- Messages ---------- */
    public static final String MSG_NO_SIGNING_KEY = "No signing key is configured: set crateo.auth.keys.signing, or "
            + "crateo.auth.keys.ephemeral=true for local runs and tests";
    public static final String MSG_INVALID_SIGNING_KEY = "Signing key %s is not a PKCS#8 PEM RSA private key";
    public static final String MSG_WEAK_SIGNING_KEY = "Signing key %s has %d bits; at least %d are required";
    public static final String MSG_DUPLICATE_SIGNING_KEY = "More than one signing key is named %s";
    public static final String MSG_SAME_AUDIENCE =
            "The business-selection audience must differ from the access-token audience %s";
    /** Client-visible detail of {@code AUTH_INVALID_REFRESH_TOKEN}. */
    public static final String DETAIL_INVALID_REFRESH_TOKEN = "Your session has ended; sign in again";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_TOKEN = "token";
    public static final String FIELD_ACCESS = "access";
    public static final String FIELD_FAMILY_ID = "familyId";
    public static final String FIELD_TOKEN_HASH = "tokenHash";
    public static final String FIELD_EXPIRES_AT = "expiresAt";
    public static final String FIELD_CLIENT_IP = "clientIp";
    public static final String FIELD_CLAIMS = "claims";
    public static final String FIELD_ENCODER = "encoder";
    public static final String FIELD_DECODER = "decoder";
    public static final String FIELD_GRACE = "grace";
    public static final String FIELD_ACCESS_TOKENS = "accessTokens";
    public static final String FIELD_AUDIT = "audit";
    public static final String FIELD_CLOCK = "clock";
    public static final String FIELD_KEYS = "keys";
    public static final String FIELD_MEMBERSHIPS = "memberships";
    public static final String FIELD_PROPERTIES = "properties";
    public static final String FIELD_RATE_LIMITER = "rateLimiter";
    public static final String FIELD_REFRESH_TOKENS = "refreshTokens";
    public static final String FIELD_REPOSITORY = "repository";
    public static final String FIELD_SIGNER = "signer";

    /**
     * Not instantiable.
     */
    private TokenConstants() {
    }
}
