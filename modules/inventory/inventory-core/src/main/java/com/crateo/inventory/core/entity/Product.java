package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_PRODUCT;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_AVG_COST;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_CATEGORY_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_REORDER_POINT;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_SKU;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_VAT_CLASS;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_PRECISION;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_AVG_COST;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_COST_PRICE;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_DETAILS;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_UNIT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_BARCODE_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MAX_SKU_LENGTH;
import static com.crateo.inventory.core.constant.product.ProductConstants.MIN_AMOUNT;
import static com.crateo.inventory.core.constant.product.ProductConstants.TABLE_PRODUCT;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.money.MoneyConstants.CURRENCY_CODE_LENGTH;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ACTIVE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_NAME;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_UPDATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_UPDATED_BY;

import com.crateo.inventory.core.enums.VatClass;
import com.crateo.inventory.core.model.product.NewUnit;
import com.crateo.inventory.core.model.product.ProductDetails;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A business's product, mapped to {@code product}, with the units it is counted and sold in. The VAT class is stored
 * as the {@code VatClass} name, the currency as its ISO 4217 code, and the cost of one base unit in kobo. Units are
 * saved with the product.
 */
@Entity
@Table(name = TABLE_PRODUCT)
public class Product extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_SKU, nullable = false, length = MAX_SKU_LENGTH)
    private String sku;

    @Column(name = COLUMN_NAME, nullable = false, length = MAX_PRODUCT_NAME_LENGTH)
    private String name;

    @Column(name = COLUMN_CATEGORY_ID)
    private @Nullable UUID categoryId;

    @Column(name = COLUMN_BARCODE, length = MAX_BARCODE_LENGTH)
    private @Nullable String barcode;

    @Column(name = COLUMN_VAT_CLASS, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String vatClass;

    @Column(name = COLUMN_CURRENCY, nullable = false, updatable = false, length = CURRENCY_CODE_LENGTH)
    private String currency;

    @Column(name = COLUMN_AVG_COST, nullable = false, precision = COST_PRECISION, scale = COST_SCALE)
    private BigDecimal avgCost;

    @Column(name = COLUMN_REORDER_POINT, nullable = false)
    private long reorderPoint;

    @Column(name = COLUMN_ACTIVE, nullable = false)
    private boolean active;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private Instant updatedAt;

    @Column(name = COLUMN_UPDATED_BY)
    private @Nullable UUID updatedBy;

    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private long version;

    @SuppressWarnings("FieldMayBeFinal")
    @OneToMany(mappedBy = ATTRIBUTE_PRODUCT, cascade = CascadeType.PERSIST)
    private List<ProductUnit> units = new ArrayList<>();

    /**
     * Required by JPA.
     */
    protected Product() {
    }

    /**
     * Creates an active product without units; add them with {@code addUnit} before saving.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the creation time
     * @param createdBy  the user creating it
     * @param businessId the business, the tenant
     * @param currency   the currency of its cost and prices
     * @param details    the SKU, name, category, barcode, VAT class and reorder point, already normalized
     * @param costPrice  the cost of one base unit, in kobo
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             object argument is null or {@code costPrice} is
     *                                                             negative
     */
    public Product(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotNull Currency currency,
            @NotNull @Valid ProductDetails details,
            @Min(MIN_AMOUNT) long costPrice
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(now, FIELD_NOW);
        Guards.requireNonNull(createdBy, FIELD_CREATED_BY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(currency, FIELD_CURRENCY);
        Guards.requireNonNull(details, FIELD_DETAILS);
        Guards.requireAtLeast(costPrice, MIN_AMOUNT, FIELD_COST_PRICE);
        this.id = id;
        this.businessId = businessId;
        this.currency = currency.getCurrencyCode();
        this.avgCost = costOf(costPrice);
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
        applyDetails(details);
    }

    /**
     * Adds a unit, saved with the product.
     *
     * @param unitId the unit's primary key (UUIDv7)
     * @param unit   its name, quantity and selling price, already normalized
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when either
     *                                                             argument is null
     */
    public void addUnit(@NotNull UUID unitId, @NotNull @Valid NewUnit unit) {
        units.add(new ProductUnit(unitId, this, unit));
    }

    /**
     * Returns the product's unit {@code unitId}. O(n) in its units, at most a dozen or so.
     *
     * @param unitId the unit
     * @return the unit, or empty when the product has no such unit
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code unitId} is null
     */
    public Optional<ProductUnit> findUnit(@NotNull UUID unitId) {
        Guards.requireNonNull(unitId, FIELD_UNIT_ID);
        return units.stream().filter(unit -> unit.getId().equals(unitId)).findFirst();
    }

    /**
     * Counts the product's active pack units, leaving out the base unit. O(n) in its units.
     *
     * @return the number of active pack units
     */
    public long activePackUnits() {
        return units.stream().filter(unit -> unit.isActive() && !unit.isBase()).count();
    }

    /**
     * Replaces the SKU, name, category, barcode, VAT class and reorder point; the version moves on when the change is
     * flushed.
     *
     * @param details   the new details, already normalized
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public void changeDetails(@NotNull @Valid ProductDetails details, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(details, FIELD_DETAILS);
        touch(updatedBy, now);
        applyDetails(details);
    }

    /**
     * Sets the cost of one base unit; the version moves on when the change is flushed.
     *
     * @param costPrice the new cost, in kobo
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code costPrice} is negative or another argument
     *                                                             is null
     */
    public void changeCost(@Min(MIN_AMOUNT) long costPrice, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireAtLeast(costPrice, MIN_AMOUNT, FIELD_COST_PRICE);
        touch(updatedBy, now);
        this.avgCost = costOf(costPrice);
    }

    /**
     * Sets the weighted average cost of one base unit, after stock was counted in at a cost; the version moves on when
     * the change is flushed.
     *
     * @param avgCost   the new average, in kobo, rounded to the scale of {@code avg_cost} with banker's rounding
     * @param updatedBy the user whose stock count changed it
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null or {@code avgCost} is negative
     */
    public void changeAverageCost(@NotNull BigDecimal avgCost, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(avgCost, FIELD_AVG_COST);
        Guards.requireAtLeast(avgCost.signum(), MIN_AMOUNT, FIELD_AVG_COST);
        touch(updatedBy, now);
        this.avgCost = avgCost.setScale(COST_SCALE, RoundingMode.HALF_EVEN);
    }

    /**
     * Deactivates or reactivates the product; the version moves on when the change is flushed.
     *
     * @param active    whether it may be bought and sold from now on
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code updatedBy} or {@code now} is null
     */
    public void changeActive(boolean active, @NotNull UUID updatedBy, @NotNull Instant now) {
        touch(updatedBy, now);
        this.active = active;
    }

    /**
     * Copies {@code details} into the product's columns.
     *
     * @param details the details, already validated
     */
    private void applyDetails(ProductDetails details) {
        this.sku = details.sku();
        this.name = details.name();
        this.categoryId = details.categoryId();
        this.barcode = details.barcode();
        this.vatClass = details.vatClass().name();
        this.reorderPoint = details.reorderPoint();
    }

    /**
     * Records who changed the product or one of its units and when; the version moves on when the change is flushed.
     *
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when either is
     *                                                             null
     */
    public void touch(@NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(updatedBy, FIELD_UPDATED_BY);
        Guards.requireNonNull(now, FIELD_NOW);
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    /**
     * Returns {@code costPrice} kobo at the scale of {@code avg_cost}. Widening a whole number's scale only adds
     * zeros, so {@code RoundingMode.UNNECESSARY} never throws here.
     *
     * @param costPrice the cost, in kobo
     * @return the cost as stored
     */
    private static BigDecimal costOf(long costPrice) {
        return BigDecimal.valueOf(costPrice).setScale(COST_SCALE, RoundingMode.UNNECESSARY);
    }

    @Override
    public @NonNull UUID getId() {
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

    /**
     * Returns the stock-keeping unit.
     *
     * @return the {@code sku}
     */
    public String getSku() {
        return sku;
    }

    /**
     * Returns the product's name.
     *
     * @return the {@code name}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the product's category.
     *
     * @return the {@code categoryId}, or {@code null} for none
     */
    public @Nullable UUID getCategoryId() {
        return categoryId;
    }

    /**
     * Returns the product's barcode.
     *
     * @return the {@code barcode}, or {@code null} for none
     */
    public @Nullable String getBarcode() {
        return barcode;
    }

    /**
     * Returns how VAT applies to the product's sales.
     *
     * @return the {@code vatClass} as a {@code VatClass}
     */
    public VatClass getVatClass() {
        return VatClass.valueOf(vatClass);
    }

    /**
     * Returns the ISO 4217 code of the product's cost and prices.
     *
     * @return the {@code currency}
     */
    public String getCurrency() {
        return currency;
    }

    /**
     * Returns the weighted average cost of one base unit, in kobo.
     *
     * @return the {@code avgCost}
     */
    public BigDecimal getAvgCost() {
        return avgCost;
    }

    /**
     * Returns the stock level, in base units, at or below which the product is low.
     *
     * @return the {@code reorderPoint}
     */
    public long getReorderPoint() {
        return reorderPoint;
    }

    /**
     * Returns whether the product may be bought and sold.
     *
     * @return {@code active}
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the user who created the product.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the product was created.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the product was last changed.
     *
     * @return the {@code updatedAt}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Returns the user who last changed the product, {@code null} until then.
     *
     * @return the {@code updatedBy}
     */
    public @Nullable UUID getUpdatedBy() {
        return updatedBy;
    }

    /**
     * Returns the optimistic-lock version.
     *
     * @return the {@code version}
     */
    public long getVersion() {
        return version;
    }

    /**
     * Returns the product's units, in the order they were loaded or added.
     *
     * @return an unmodifiable view of the {@code units}
     */
    public List<ProductUnit> getUnits() {
        return Collections.unmodifiableList(units);
    }
}
