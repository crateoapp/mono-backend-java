package com.crateo.platform.core.persistence.testentity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * Test entity for the persistence integration test. Its camelCase names prove the snake_case naming strategy maps
 * them to the {@code stock_movement} table and {@code business_id} column created by the test changelog.
 */
@Entity
public class StockMovement {

    @Id
    private long id;

    private long businessId;

    /**
     * Required by JPA.
     */
    protected StockMovement() {
    }

    /**
     * Creates a movement row.
     *
     * @param id         the primary key
     * @param businessId the owning business
     */
    public StockMovement(long id, long businessId) {
        this.id = id;
        this.businessId = businessId;
    }

    /**
     * Returns the primary key.
     *
     * @return the {@code id}
     */
    public long getId() {
        return id;
    }

    /**
     * Returns the owning business.
     *
     * @return the {@code businessId}
     */
    public long getBusinessId() {
        return businessId;
    }
}
