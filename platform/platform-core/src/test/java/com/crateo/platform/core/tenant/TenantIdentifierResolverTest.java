package com.crateo.platform.core.tenant;

import static com.crateo.platform.core.tenant.TenantConstants.SYSTEM_TENANT_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TenantIdentifierResolver}: what Hibernate gets inside a tenant scope, a system scope and no
 * scope, and which identifier counts as root.
 */
class TenantIdentifierResolverTest {

    private static final TenantId TENANT = TenantId.of(Ids.newId());

    private final TenantIdentifierResolver resolver = new TenantIdentifierResolver();

    /**
     * Verifies a tenant scope resolves to that tenant's ID.
     */
    @Test
    void tenantScopeResolvesToTenantId() {
        TenantContext.runAs(TENANT, () ->
                assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(TENANT.value()));
    }

    /**
     * Verifies a system scope resolves to {@code SYSTEM_TENANT_ID}, the root tenant.
     */
    @Test
    void systemScopeResolvesToSystemTenant() {
        TenantContext.runAsSystem(() ->
                assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(SYSTEM_TENANT_ID));
    }

    /**
     * Verifies no scope resolves to {@code null}, which makes Hibernate refuse sessions over tenant entities.
     */
    @Test
    void noScopeResolvesToNull() {
        assertThat(resolver.resolveCurrentTenantIdentifier()).isNull();
    }

    /**
     * Verifies only {@code SYSTEM_TENANT_ID} is root: not a real tenant, and not {@code null}.
     */
    @Test
    void onlySystemTenantIsRoot() {
        assertThat(resolver.isRoot(SYSTEM_TENANT_ID)).isTrue();
        assertThat(resolver.isRoot(TENANT.value())).isFalse();
        assertThat(resolver.isRoot(null)).isFalse();
    }

    /**
     * Verifies Hibernate is asked to check that a reused contextual session belongs to the current tenant.
     */
    @Test
    void validatesExistingSessions() {
        assertThat(resolver.validateExistingCurrentSessions()).isTrue();
    }
}
