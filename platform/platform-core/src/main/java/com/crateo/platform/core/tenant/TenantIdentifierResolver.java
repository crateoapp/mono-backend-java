package com.crateo.platform.core.tenant;

import static com.crateo.platform.core.tenant.TenantConstants.SYSTEM_TENANT_ID;

import com.crateo.platform.contracts.tenant.TenantId;
import java.util.UUID;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.jspecify.annotations.Nullable;

/**
 * Gives Hibernate the tenant of the current {@code TenantContext} scope, which every {@code @TenantId} entity then
 * filters and stamps by. Hibernate creates it from its class name (see {@code ModulePersistenceFactory}); it holds no
 * state, so one instance per module is fine.
 *
 * <p>Outside any scope it returns {@code null}: Hibernate then refuses to open a session over {@code @TenantId}
 * entities ("no tenant identifier specified"), while a session that never touches tenant data still works. Inside a
 * system scope it returns {@code SYSTEM_TENANT_ID}, the root tenant, which turns the tenant filter off.
 */
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    /**
     * Returns the current tenant's ID, {@code SYSTEM_TENANT_ID} when running as system, or {@code null} outside any
     * scope.
     *
     * @return the tenant identifier for the session being opened
     */
    @Override
    public @Nullable UUID resolveCurrentTenantIdentifier() {
        if (TenantContext.isSystem()) {
            return SYSTEM_TENANT_ID;
        }
        return TenantContext.currentIfPresent().map(TenantId::value).orElse(null);
    }

    /**
     * Returns {@code true}, so Hibernate checks that a contextual session it reuses belongs to the current tenant.
     *
     * @return {@code true}
     */
    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }

    /**
     * Returns whether {@code tenantId} is the system (root) tenant, for which Hibernate applies no tenant filter.
     *
     * @param tenantId the session's tenant identifier; {@code null} for a session opened outside any scope
     * @return {@code true} for {@code SYSTEM_TENANT_ID}, {@code false} otherwise (including {@code null})
     */
    @Override
    public boolean isRoot(@Nullable UUID tenantId) {
        return SYSTEM_TENANT_ID.equals(tenantId);
    }
}
