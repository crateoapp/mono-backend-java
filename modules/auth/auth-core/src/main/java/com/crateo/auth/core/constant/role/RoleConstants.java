package com.crateo.auth.core.constant.role;

import com.crateo.platform.contracts.security.Role;
import java.util.Set;

/**
 * Constants for the role sets that invites give and members hold: the rules and their messages.
 */
public final class RoleConstants {

    /* ---------- Role rules ---------- */
    /** Fewest entries one role set may hold. */
    public static final int MIN_ROLE_ENTRIES = 1;
    /** Most entries one role set may hold, so a set gives roles at no more than 10 locations. */
    public static final int MAX_ROLE_ENTRIES = 10;
    /** Roles that apply at every location: a set holding one holds only that entry, with no location. */
    public static final Set<Role> BUSINESS_WIDE_ROLES = Set.of(Role.OWNER, Role.ACCOUNTANT);

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ROLES = "roles";

    /* ---------- Messages ---------- */
    /** An {@code OWNER} or {@code ACCOUNTANT} entry came with a location or with other entries. */
    public static final String DETAIL_BUSINESS_WIDE_ROLE_ALONE =
            "%s applies at every location: it must be the only role, with no locationId";
    /** A location-scoped role came without a location. */
    public static final String DETAIL_LOCATION_REQUIRED = "%s needs a locationId";
    /** Two entries named the same location. */
    public static final String DETAIL_DUPLICATE_LOCATION = "A location may appear only once in the roles";
    /** A location is unknown, inactive or another business's; the detail never says which. */
    public static final String DETAIL_UNKNOWN_LOCATIONS = "One or more locations were not found";

    /**
     * Not instantiable.
     */
    private RoleConstants() {
    }
}
