package com.crateo.auth.core.enums;

/**
 * Whether a membership grants access to its business.
 */
public enum MembershipStatus {

    /** The user can sign in to the business. */
    ACTIVE,

    /** The user was removed from the business: no sign-in, past actions stay attributed to them. */
    DEACTIVATED
}
