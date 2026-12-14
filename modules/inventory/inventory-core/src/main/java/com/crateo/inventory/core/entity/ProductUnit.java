package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.product.ProductConstants.BASE_UNIT_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_BASE_QTY;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_PRODUCT;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_SELL_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.product.ProductConstants.TABLE_PRODUCT_UNIT;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ACTIVE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;

import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A unit a product is counted or sold in, mapped to {@code product_unit}: the base unit holds 1, a pack unit a whole
 * number of base units. Its quantity never changes. Created only through {@code Product.addUnit}; every change is
 * recorded on the product with {@code Product.touch}, which moves its version on.
 */
@Entity
@Table(name = TABLE_PRODUCT_UNIT)
public class ProductUnit extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = COLUMN_PRODUCT_ID, nullable = false, updatable = false)
    private Product product;

    @Column(name = COLUMN_NAME, nullable = false, length = MAX_UNIT_NAME_LENGTH)
    private String name;

    @Column(name = COLUMN_BASE_QTY, nullable = false, updatable = false)
    private long baseQty;

    @Column(name = COLUMN_SELL_PRICE)
    private @Nullable Long sellPrice;

    @Column(name = COLUMN_ACTIVE, nullable = false)
    private boolean active;

    /**
     * Required by JPA.
     */
    protected ProductUnit() {
    }

    /**
     * Creates an active unit of {@code product}, in the product's business.
     *
     * @param id      the primary key (UUIDv7)
     * @param product the product it belongs to
     * @param unit    its name, quantity and selling price, already validated and normalized
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    ProductUnit(@NotNull UUID id, @NotNull Product product, @NotNull @Valid NewUnit unit) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(product, FIELD_PRODUCT);
        Guards.requireNonNull(unit, FIELD_UNIT);
        this.id = id;
        this.businessId = product.getBusinessId();
        this.product = product;
        this.name = unit.name();
        this.baseQty = unit.baseQty();
        this.sellPrice = unit.sellPrice();
        this.active = true;
    }

    /**
     * Renames the unit; its product records the change.
     *
     * @param name the new name, already normalized
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code name} is blank or too long
     */
    public void rename(@NotBlank @Size(max = MAX_UNIT_NAME_LENGTH) String name) {
        Guards.requireNotBlank(name, FIELD_NAME);
        Guards.requireMaxLength(name, MAX_UNIT_NAME_LENGTH, FIELD_NAME);
        this.name = name;
    }

    /**
     * Sets or clears the selling price of one of this unit; its product records the change.
     *
     * @param sellPrice the new price, in kobo, or {@code null} when not sold in it
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code sellPrice} is negative
     */
    public void changeSellPrice(@Nullable @Min(MIN_AMOUNT) Long sellPrice) {
        if (Objects.nonNull(sellPrice)) {
            Guards.requireAtLeast(sellPrice, MIN_AMOUNT, FIELD_SELL_PRICE);
        }
        this.sellPrice = sellPrice;
    }

    /**
     * Deactivates or reactivates the unit; its product records the change.
     *
     * @param active whether the product may be bought and sold in it from now on
     */
    public void changeActive(boolean active) {
        this.active = active;
    }

    /**
     * Tells whether this is the product's base unit, the one holding 1.
     *
     * @return {@code true} when {@code baseQty} is {@code BASE_UNIT_QTY}
     */
    public boolean isBase() {
        return baseQty == BASE_UNIT_QTY;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the unit's name.
     *
     * @return the {@code name}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns how many base units one of this unit holds.
     *
     * @return the {@code baseQty}; 1 for the base unit
     */
    public long getBaseQty() {
        return baseQty;
    }

    /**
     * Returns the selling price of one of this unit, in kobo.
     *
     * @return the {@code sellPrice}, or {@code null} when not set
     */
    public @Nullable Long getSellPrice() {
        return sellPrice;
    }

    /**
     * Returns whether the product may still be bought and sold in this unit.
     *
     * @return {@code active}
     */
    public boolean isActive() {
        return active;
    }
}
