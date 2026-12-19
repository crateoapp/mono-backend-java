package com.crateo.platform.core.persistence;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;

import com.crateo.platform.contracts.Guards;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NullUnmarked;

/**
 * Base of every tenant table: the UUIDv7 {@code id} and the {@code business_id} that Hibernate fills from the
 * tenant context and filters every query by.
 */
@MappedSuperclass
@NullUnmarked
public abstract class TenantEntity extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    /**
     * Required by JPA.
     */
    protected TenantEntity() {
    }

    /**
     * Sets the key and the tenant of a new row.
     *
     * @param id         the primary key (UUIDv7)
     * @param businessId the business, the tenant
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when either
     *                                                             argument is null
     */
    protected TenantEntity(@NotNull UUID id, @NotNull UUID businessId) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        this.id = id;
        this.businessId = businessId;
    }

    @Override
    public UUID getId() {
        return id;
    }

    /**
     * Returns the business, the tenant.
     *
     * @return the {@code businessId}
     */
    public UUID getBusinessId() {
        return businessId;
    }
}
