package com.crateo.auth.core.constant;

/**
 * Constants for managing a business's members: changing their status.
 */
public final class MemberConstants {

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_STATUS = "status";
    public static final String FIELD_CHANGED_BY = "changedBy";

    /* ---------- Messages ---------- */
    /** The caller named themselves. */
    public static final String DETAIL_CANNOT_DEACTIVATE_SELF = "You can't deactivate yourself";
    /** The member is the business's only active owner. */
    public static final String DETAIL_LAST_OWNER = "The business's only owner can't be deactivated";
    /** The user isn't a member of the business. */
    public static final String DETAIL_MEMBER_NOT_FOUND = "No member found";
    /** The member has no {@code app_user} row; users are never deleted, so this is a bug. */
    public static final String MSG_MEMBER_USER_MISSING = "Member %s has no account";

    /* ---------- Log-safe text ---------- */
    /** {@code MemberChange.toString}: the client IP left out. */
    public static final String MEMBER_CHANGE_TO_STRING_FORMAT =
            "MemberChange[userId=%s, status=%s, changedBy=%s, businessId=%s]";

    /**
     * Not instantiable.
     */
    private MemberConstants() {
    }
}
