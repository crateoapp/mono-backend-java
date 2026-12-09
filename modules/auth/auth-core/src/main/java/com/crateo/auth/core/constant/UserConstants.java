package com.crateo.auth.core.constant;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Constants for users and memberships: the "every location" marker, the email shape, the tables and columns, the
 * membership queries and their parameters, and the user field names.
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
    public static final int PASSWORD_HASH_COLUMN_LENGTH = 255;

    /* ---------- Queries ---------- */
    public static final String PARAM_USER_ID = "userId";
    public static final String PARAM_BUSINESS_ID = "businessId";
    public static final String PARAM_STATUS = "status";
    /** Every role of a user's memberships in one status, across businesses, in one query. */
    public static final String QUERY_GRANTS = "select new com.crateo.auth.core.model.MembershipGrant("
            + "m.businessId, r.locationId, r.role) from Membership m join MembershipRole r on r.membershipId = m.id "
            + "where m.userId = :" + PARAM_USER_ID + " and m.status = :" + PARAM_STATUS;
    /** {@code QUERY_GRANTS} limited to one business. */
    public static final String QUERY_BUSINESS_GRANTS = QUERY_GRANTS + " and m.businessId = :" + PARAM_BUSINESS_ID;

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

    /**
     * Not instantiable.
     */
    private UserConstants() {
    }
}
