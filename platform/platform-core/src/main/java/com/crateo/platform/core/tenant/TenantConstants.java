package com.crateo.platform.core.tenant;

/**
 * Constants for {@code TenantContext}: the scope names used in messages, and the tenancy messages. The system tenant's
 * ID is {@code Constants.SYSTEM_TENANT_ID} in {@code platform-contracts}, so {@code TenantId} can use it too.
 */
public final class TenantConstants {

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
