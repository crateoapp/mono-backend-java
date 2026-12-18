package com.crateo.inventory.core.entity;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_PRODUCT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_LOCATION_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_RESERVED;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.TABLE_STOCK_BALANCE;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;

/**
 * How much of a product a location holds, in base units, mapped to {@code stock_balance}. It changes only with a
 * {@code StockMovement}, written in the same transaction by {@code StockLedger} while it holds the row's lock. The
 * version counts the changes.
 */
@Entity
@Table(name = TABLE_STOCK_BALANCE)
public class StockBalance extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_LOCATION_ID, nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = COLUMN_PRODUCT_ID, nullable = false, updatable = false)
    private UUID productId;

    @Column(name = COLUMN_ON_HAND, nullable = false)
    private long onHand;

    @Column(name = COLUMN_RESERVED, nullable = false)
    private long reserved;

    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private long version;

    /**
     * Required by JPA.
     */
    protected StockBalance() {
    }

    /**
     * Creates an empty balance of {@code productId} at {@code locationId}.
     *
     * @param id         the primary key (UUIDv7)
     * @param businessId the business, the tenant
     * @param locationId the location
     * @param productId  the product
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public StockBalance(
            @NotNull UUID id,
            @NotNull UUID businessId,
            @NotNull UUID locationId,
            @NotNull UUID productId
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(locationId, FIELD_LOCATION_ID);
        Guards.requireNonNull(productId, FIELD_PRODUCT_ID);
        this.id = id;
        this.businessId = businessId;
        this.locationId = locationId;
        this.productId = productId;
    }

    /**
     * Moves the on-hand by {@code qtyBase}; the version moves on when the change is flushed.
     *
     * @param qtyBase the signed change, in base units
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when the
     *                                                             result would be below zero
     */
    public void apply(long qtyBase) {
        long result = Math.addExact(onHand, qtyBase);
        Guards.requireAtLeast(result, NO_STOCK, FIELD_ON_HAND);
        this.onHand = result;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the location.
     *
     * @return the {@code locationId}
     */
    public UUID getLocationId() {
        return locationId;
    }

    /**
     * Returns the product.
     *
     * @return the {@code productId}
     */
    public UUID getProductId() {
        return productId;
    }

    /**
     * Returns the quantity held, in base units.
     *
     * @return the {@code onHand}, never negative
     */
    public long getOnHand() {
        return onHand;
    }

    /**
     * Returns the quantity held for open orders, in base units.
     *
     * @return the {@code reserved}
     */
    public long getReserved() {
        return reserved;
    }

    /**
     * Returns the number of changes made to the balance.
     *
     * @return the {@code version}
     */
    public long getVersion() {
        return version;
    }
}
