package com.crateo.platform.core.tenant;

import java.util.UUID;

/**
 * Constants for {@code TenantContext}: the system tenant, the scope names used in messages, and the tenancy messages.
 */
public final class TenantConstants {

    /**
     * The tenant identifier Hibernate sees inside a system scope. It is the root tenant, so no tenant filter applies.
     * Never a real business ID (UUIDv7 IDs are never all zeros).
     */
    public static final UUID SYSTEM_TENANT_ID = new UUID(0L, 0L);
    public static final String MSG_NO_TENANT =
            "No tenant is set: run this code inside TenantContext.runAs or TenantContext.runAsSystem";
    public static final String MSG_SYSTEM_SCOPE_HAS_NO_TENANT =
            "Running as system, which has no tenant: run tenant work inside TenantContext.runAs";
    public static final String MSG_TENANT_SWITCH = "Already running as %s; cannot switch to %s";
    public static final String SCOPE_SYSTEM = "system";
    public static final String SCOPE_TENANT_FORMAT = "tenant %s";
    public static final String FIELD_TENANT = "tenant";

    /**
     * Not instantiable.
     */
    private TenantConstants() {
    }
}
