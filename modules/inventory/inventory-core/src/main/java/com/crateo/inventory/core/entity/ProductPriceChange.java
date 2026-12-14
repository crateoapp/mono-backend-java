package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_NEW_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_OLD_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_PRECISION;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRICE_CHANGE;
import static com.crateo.inventory.core.constant.product.ProductConstants.TABLE_PRODUCT_PRICE_CHANGE;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.inventory.core.model.product.PriceChange;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One change to a product's cost or a unit's selling price, mapped to {@code product_price_change}; only ever
 * inserted. Amounts are in kobo.
 */
@Entity
@Immutable
@Table(name = TABLE_PRODUCT_PRICE_CHANGE)
public class ProductPriceChange extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_PRODUCT_ID, nullable = false, updatable = false)
    private UUID productId;

    @Column(name = COLUMN_UNIT_ID, updatable = false)
    private @Nullable UUID unitId;

    @Column(name = COLUMN_OLD_PRICE, updatable = false, precision = COST_PRECISION, scale = COST_SCALE)
    private @Nullable BigDecimal oldPrice;

    @Column(name = COLUMN_NEW_PRICE, updatable = false, precision = COST_PRECISION, scale = COST_SCALE)
    private @Nullable BigDecimal newPrice;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Required by JPA.
     */
    protected ProductPriceChange() {
    }

    /**
     * Records a price change.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the change time
     * @param createdBy  the user who made the change
     * @param businessId the business, the tenant
     * @param change     the product, the unit (or {@code null} for the cost), and the old and new price
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public ProductPriceChange(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotNull @Valid PriceChange change
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(change, FIELD_PRICE_CHANGE);
        this.id = id;
        this.businessId = businessId;
        this.productId = change.productId();
        this.unitId = change.unitId();
        this.oldPrice = change.oldPrice();
        this.newPrice = change.newPrice();
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the product whose price changed.
     *
     * @return the {@code productId}
     */
    public UUID getProductId() {
        return productId;
    }

    /**
     * Returns the unit whose selling price changed.
     *
     * @return the {@code unitId}, or {@code null} for the product's cost
     */
    public @Nullable UUID getUnitId() {
        return unitId;
    }

    /**
     * Returns the price before the change, in kobo.
     *
     * @return the {@code oldPrice}, or {@code null} when none was set
     */
    public @Nullable BigDecimal getOldPrice() {
        return oldPrice;
    }

    /**
     * Returns the price after the change, in kobo.
     *
     * @return the {@code newPrice}, or {@code null} when it was cleared
     */
    public @Nullable BigDecimal getNewPrice() {
        return newPrice;
    }

    /**
     * Returns the user who made the change.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the change was made.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
