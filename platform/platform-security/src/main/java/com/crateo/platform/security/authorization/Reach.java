package com.crateo.platform.security.authorization;

/**
 * Where a role's permission applies (PRD §5: "All" versus "Assigned").
 */
public enum Reach {

    /** Every location of the business, whichever locations the user is assigned to. */
    ALL,

    /** Only the locations where the user holds this role; every location when the role is held for {@code *}. */
    ASSIGNED
}
