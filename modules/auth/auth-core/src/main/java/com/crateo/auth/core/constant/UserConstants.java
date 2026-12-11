package com.crateo.auth.core.constant;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Constants for users and memberships: the "every location" marker, the email shape, the tables and columns, the
 * user field names, and the access cache. The membership queries are written in full on {@code MembershipRepo}.
 */
public final class UserConstants {

    /** The {@code location_id} of a role that applies at every location; never a real location (UUIDv7). */
    public static final UUID ALL_LOCATIONS_ID = new UUID(0L, 0L);

    /* ---------- Email addresses ---------- */
    /** Longest email address allowed (RFC 5321 path limit), the size of {@code app_user.email}. */
    public static final int MAX_EMAIL_LENGTH = 254;
    /**
     * A pragmatic email shape: one {@code @}, no spaces, and a domain with at least one dot. Full RFC 5322 is not
     * attempted; the address is proven by the verification email. Possessive quantifiers ({@code ++}) stop
     * backtracking, so long inputs cannot overflow the stack; they match the same strings because no part can match
     * the character that ends it. A string so {@code @Pattern} can use it.
     */
    public static final String EMAIL_REGEX = "[^@\\s]++@[^@\\s.]++(?:\\.[^@\\s.]++)++";
    /** Compiled {@code EMAIL_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern EMAIL_PATTERN = Pattern.compile(EMAIL_REGEX);
    public static final char EMAIL_AT = '@';
    /** Masked address for logs: the first character of the local part, then {@code ***}, then {@code @domain}. */
    public static final String MASKED_EMAIL_FORMAT = "%s***%s";
    /** Shown in place of an address that is missing or not shaped like one, so raw input never reaches a log. */
    public static final String FULLY_MASKED_EMAIL = "****";

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_APP_USER = "app_user";
    public static final String TABLE_MEMBERSHIP = "membership";
    public static final String TABLE_MEMBERSHIP_ROLE = "membership_role";
    public static final String COLUMN_EMAIL = "email";
    public static final String COLUMN_PASSWORD_HASH = "password_hash";
    public static final String COLUMN_AUTH_VERSION = "auth_version";
    public static final String COLUMN_STATUS = "status";
    public static final String COLUMN_MEMBERSHIP_ID = "membership_id";
    public static final String COLUMN_LOCATION_ID = "location_id";
    public static final String COLUMN_ROLE = "role";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_EMAIL = "email";
    public static final String FIELD_USER_ID = "userId";
    public static final String FIELD_PASSWORD_HASH = "passwordHash";
    public static final String FIELD_MEMBERSHIP_ID = "membershipId";
    public static final String FIELD_LOCATION_ID = "locationId";
    public static final String FIELD_ROLE = "role";
    public static final String FIELD_NOW = "now";
    public static final String FIELD_ID = "id";
    public static final String FIELD_ACL = "acl";
    public static final String FIELD_AUTH_VERSION = "authVersion";

    /* ---------- Access cache ---------- */
    /**
     * A user's cached access within the module's cache; {@code GenerationalCachingTemplateService.getGenerationalKey}
     * turns it into {@code crateo:auth:cache:access:<userId>}, the design doc's read-through cache prefix.
     */
    public static final String ACCESS_CACHE_KEY_FORMAT = "access:%s";
    public static final String DEFAULT_ACCESS_CACHE_ENABLED = "true";
    /** Long, because every change to a user's access invalidates the entry; the TTL only bounds a lost invalidation. */
    public static final String DEFAULT_ACCESS_CACHE_TTL = "24h";
    /** How long one cache call waits for Redis before the read goes to MySQL instead. */
    public static final String DEFAULT_ACCESS_CACHE_TIMEOUT = "50ms";

    /* ---------- Log-safe text ---------- */
    /** {@code AppUserModel.toString}: the password hash is never printed. */
    public static final String APP_USER_MODEL_TO_STRING_FORMAT =
            "AppUserModel[id=%s, passwordHash=****, authVersion=%d]";

    /**
     * Not instantiable.
     */
    private UserConstants() {
    }
}
