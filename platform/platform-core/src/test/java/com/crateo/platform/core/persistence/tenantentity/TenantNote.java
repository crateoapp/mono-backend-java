package com.crateo.platform.core.persistence.tenantentity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

/**
 * Tenant-owned test entity for {@code TenantIsolationIntegrationTest}, mapped to the {@code tenant_note} table. Kept
 * in its own package so the other persistence tests, which scan {@code testentity}, never see a {@code @TenantId}
 * entity.
 */
@Entity
public class TenantNote {

    @Id
    private UUID id;

    @TenantId
    private @Nullable UUID businessId;

    /**
     * Required by JPA.
     */
    protected TenantNote() {
    }

    /**
     * Creates a note whose {@code businessId} Hibernate fills in from the current tenant.
     *
     * @param id the primary key
     */
    public TenantNote(UUID id) {
        this.id = id;
    }

    /**
     * Creates a note for an explicit business, as system code would.
     *
     * @param id         the primary key
     * @param businessId the owning business
     */
    public TenantNote(UUID id, UUID businessId) {
        this.id = id;
        this.businessId = businessId;
    }

    /**
     * Returns the primary key.
     *
     * @return the {@code id}
     */
    public UUID getId() {
        return id;
    }

    /**
     * Returns the owning business, once Hibernate has set it.
     *
     * @return the {@code businessId}, or {@code null} before the first save
     */
    public @Nullable UUID getBusinessId() {
        return businessId;
    }
}
