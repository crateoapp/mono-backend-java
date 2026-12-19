package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.location.LocationConstants.COLUMN_TYPE;
import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_PRECISION;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_BALANCE_AFTER;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_ENTERED_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_ENTERED_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_IDEMPOTENCY_KEY;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_LOCATION_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_QTY_BASE;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_REASON;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_REVERSES_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_SOURCE_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_SOURCE_TYPE;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_DRAFT;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_ON_HAND;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REQUEST;
import static com.crateo.inventory.core.constant.stock.StockConstants.MAX_REASON_LENGTH;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.stock.StockConstants.TABLE_STOCK_MOVEMENT;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.MAX_IDEMPOTENCY_KEY_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_AT;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CREATED_BY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.inventory.core.enums.MovementType;
import com.crateo.inventory.core.enums.SourceType;
import com.crateo.inventory.core.model.stock.MovementSource;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.PostingRequest;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One row of the stock ledger, mapped to {@code stock_movement}: a signed change of one product's quantity at one
 * location, with the on-hand it left. Rows are only inserted, never changed or deleted; a mistake is undone by a
 * reversing movement that points back at it. Built by {@code StockLedger}.
 */
@Entity
@Immutable
@Table(name = TABLE_STOCK_MOVEMENT)
public class StockMovement extends AssignedIdEntity {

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

    @Column(name = COLUMN_QTY_BASE, nullable = false, updatable = false)
    private long qtyBase;

    @Column(name = COLUMN_ENTERED_UNIT_ID, nullable = false, updatable = false)
    private UUID enteredUnitId;

    @Column(name = COLUMN_ENTERED_QTY, nullable = false, updatable = false)
    private long enteredQty;

    @Column(name = COLUMN_UNIT_COST, nullable = false, updatable = false, precision = COST_PRECISION,
            scale = COST_SCALE)
    private BigDecimal unitCost;

    @Column(name = COLUMN_TYPE, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String type;

    @Column(name = COLUMN_REASON, updatable = false, length = MAX_REASON_LENGTH)
    private @Nullable String reason;

    @Column(name = COLUMN_REVERSES_ID, updatable = false)
    private @Nullable UUID reversesId;

    @Column(name = COLUMN_SOURCE_TYPE, updatable = false, length = ENUM_COLUMN_LENGTH)
    private @Nullable String sourceType;

    @Column(name = COLUMN_SOURCE_ID, updatable = false)
    private @Nullable UUID sourceId;

    @Column(name = COLUMN_BALANCE_AFTER, nullable = false, updatable = false)
    private long balanceAfter;

    @Column(name = COLUMN_IDEMPOTENCY_KEY, nullable = false, updatable = false, length = MAX_IDEMPOTENCY_KEY_LENGTH)
    private String idempotencyKey;

    @Column(name = COLUMN_CREATED_BY, nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Required by JPA.
     */
    protected StockMovement() {
    }

    /**
     * Creates a movement of {@code draft} posted by {@code request}; only {@code StockLedger} calls this, once it has
     * checked the stock.
     *
     * @param id           the primary key (UUIDv7)
     * @param businessId   the business, the tenant
     * @param request      the location, user and key of the posting
     * @param draft        the product, quantity, cost, type, reason and reversed movement
     * @param balanceAfter the on-hand at the location right after it
     * @param createdAt    when it was posted
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             object argument is null or {@code balanceAfter} is
     *                                                             negative
     */
    public StockMovement(
            @NotNull UUID id,
            @NotNull UUID businessId,
            @NotNull PostingRequest request,
            @NotNull MovementDraft draft,
            @Min(NO_STOCK) long balanceAfter,
            @NotNull Instant createdAt
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(request, FIELD_REQUEST);
        Guards.requireNonNull(draft, FIELD_DRAFT);
        Guards.requireAtLeast(balanceAfter, NO_STOCK, FIELD_ON_HAND);
        Guards.requireNonNull(createdAt, FIELD_NOW);
        this.id = id;
        this.businessId = businessId;
        this.locationId = request.locationId();
        this.productId = draft.productId();
        this.qtyBase = draft.qtyBase();
        this.enteredUnitId = draft.enteredUnitId();
        this.enteredQty = draft.enteredQty();
        this.unitCost = draft.unitCost();
        this.type = draft.type().name();
        this.reason = draft.reason();
        this.reversesId = draft.reversesId();
        MovementSource source = draft.source();
        this.sourceType = Objects.isNull(source) ? null : source.type().name();
        this.sourceId = Objects.isNull(source) ? null : source.id();
        this.balanceAfter = balanceAfter;
        this.idempotencyKey = request.idempotencyKey().value();
        this.createdBy = request.userId();
        this.createdAt = createdAt;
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
     * Returns the signed change, in base units.
     *
     * @return the {@code qtyBase}
     */
    public long getQtyBase() {
        return qtyBase;
    }

    /**
     * Returns the unit the quantity was entered in.
     *
     * @return the {@code enteredUnitId}
     */
    public UUID getEnteredUnitId() {
        return enteredUnitId;
    }

    /**
     * Returns the signed quantity in the unit it was entered in.
     *
     * @return the {@code enteredQty}
     */
    public long getEnteredQty() {
        return enteredQty;
    }

    /**
     * Returns the value of one base unit, in kobo.
     *
     * @return the {@code unitCost}
     */
    public BigDecimal getUnitCost() {
        return unitCost;
    }

    /**
     * Returns what the movement is.
     *
     * @return the {@code type} as a {@code MovementType}
     */
    public MovementType getType() {
        return MovementType.valueOf(type);
    }

    /**
     * Returns why the movement was made.
     *
     * @return the {@code reason}, or {@code null} when none was given
     */
    public @Nullable String getReason() {
        return reason;
    }

    /**
     * Returns the movement this one reverses.
     *
     * @return the {@code reversesId}, or {@code null} when it reverses none
     */
    public @Nullable UUID getReversesId() {
        return reversesId;
    }

    /**
     * Returns the kind of document the movement came from.
     *
     * @return the {@code sourceType} as a {@code SourceType}, or {@code null} when it came from none
     */
    public @Nullable SourceType getSourceType() {
        return Objects.isNull(sourceType) ? null : SourceType.valueOf(sourceType);
    }

    /**
     * Returns the document the movement came from.
     *
     * @return the {@code sourceId}, or {@code null} when it came from none
     */
    public @Nullable UUID getSourceId() {
        return sourceId;
    }

    /**
     * Returns the on-hand at the location right after the movement.
     *
     * @return the {@code balanceAfter}
     */
    public long getBalanceAfter() {
        return balanceAfter;
    }

    /**
     * Returns the user who posted the movement.
     *
     * @return the {@code createdBy}
     */
    public UUID getCreatedBy() {
        return createdBy;
    }

    /**
     * Returns when the movement was posted.
     *
     * @return the {@code createdAt}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
