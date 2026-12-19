package com.crateo.order.core.entity;

import static com.crateo.order.core.constant.PurchaseOrderConstants.ATTRIBUTE_PURCHASE_ORDER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_BASE_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_LINE_NO;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_NET_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_PRODUCT_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_PRODUCT_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_PURCHASE_ORDER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_QUANTITY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_SKU;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_UNIT_BASE_QTY;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_UNIT_COST_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_UNIT_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_UNIT_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_VAT_CLASS;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_VAT_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_LINE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_PRODUCT_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_SKU_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_UNIT_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.TABLE_PURCHASE_ORDER_LINE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;

import com.crateo.order.core.model.LineAmounts;
import com.crateo.order.core.model.ResolvedLine;
import com.crateo.order.core.util.PurchaseOrderPricing;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.tax.VatClass;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * One line of a {@code PurchaseOrder}, mapped to {@code purchase_order_line}: a product in a unit, how many, at what
 * cost, with the names and amounts as they were when the order was saved. Never changed: editing a draft replaces its
 * lines. Created through {@code PurchaseOrder.addLine}.
 */
@Entity
@Table(name = TABLE_PURCHASE_ORDER_LINE)
public class PurchaseOrderLine extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = COLUMN_PURCHASE_ORDER_ID, nullable = false, updatable = false)
    private PurchaseOrder purchaseOrder;

    @Column(name = COLUMN_LINE_NO, nullable = false, updatable = false)
    private int lineNo;

    @Column(name = COLUMN_PRODUCT_ID, nullable = false, updatable = false)
    private UUID productId;

    @Column(name = COLUMN_UNIT_ID, nullable = false, updatable = false)
    private UUID unitId;

    @Column(name = COLUMN_SKU, nullable = false, updatable = false, length = MAX_SKU_LENGTH)
    private String sku;

    @Column(name = COLUMN_PRODUCT_NAME, nullable = false, updatable = false, length = MAX_PRODUCT_NAME_LENGTH)
    private String productName;

    @Column(name = COLUMN_UNIT_NAME, nullable = false, updatable = false, length = MAX_UNIT_NAME_LENGTH)
    private String unitName;

    @Column(name = COLUMN_UNIT_BASE_QTY, nullable = false, updatable = false)
    private long unitBaseQty;

    @Column(name = COLUMN_QUANTITY, nullable = false, updatable = false)
    private long quantity;

    @Column(name = COLUMN_BASE_QUANTITY, nullable = false, updatable = false)
    private long baseQuantity;

    @Column(name = COLUMN_UNIT_COST_MINOR, nullable = false, updatable = false)
    private long unitCostMinor;

    @Column(name = COLUMN_VAT_CLASS, nullable = false, updatable = false, length = ENUM_COLUMN_LENGTH)
    private String vatClass;

    @Column(name = COLUMN_NET_MINOR, nullable = false, updatable = false)
    private long netMinor;

    @Column(name = COLUMN_VAT_MINOR, nullable = false, updatable = false)
    private long vatMinor;

    /**
     * Required by JPA.
     */
    protected PurchaseOrderLine() {
    }

    /**
     * Creates line {@code lineNo} of {@code purchaseOrder}, in its business, and prices it; only
     * {@code PurchaseOrder.addLine} calls this.
     *
     * @param id            the primary key (UUIDv7)
     * @param purchaseOrder the order it belongs to
     * @param lineNo        its position on the order, from 1
     * @param line          the resolved line
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null, or the amounts overflow
     */
    PurchaseOrderLine(
            @NotNull UUID id,
            @NotNull PurchaseOrder purchaseOrder,
            int lineNo,
            @NotNull @Valid ResolvedLine line
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(purchaseOrder, ATTRIBUTE_PURCHASE_ORDER);
        Guards.requireNonNull(line, FIELD_LINE);
        LineAmounts amounts = PurchaseOrderPricing.price(line, lineNo);
        this.id = id;
        this.businessId = purchaseOrder.getBusinessId();
        this.purchaseOrder = purchaseOrder;
        this.lineNo = lineNo;
        this.productId = line.line().productId();
        this.unitId = line.line().unitId();
        this.sku = line.sku();
        this.productName = line.productName();
        this.unitName = line.unitName();
        this.unitBaseQty = line.unitBaseQty();
        this.quantity = line.line().quantity();
        this.baseQuantity = amounts.baseQuantity();
        this.unitCostMinor = line.line().unitCostMinor();
        this.vatClass = line.vatClass().name();
        this.netMinor = amounts.netMinor();
        this.vatMinor = amounts.vatMinor();
    }

    @Override
    public UUID getId() {
        return id;
    }

    /**
     * Returns the line's position on the order.
     *
     * @return the {@code lineNo}, from 1
     */
    public int getLineNo() {
        return lineNo;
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
     * Returns the unit the quantity is counted in.
     *
     * @return the {@code unitId}
     */
    public UUID getUnitId() {
        return unitId;
    }

    /**
     * Returns the product's SKU when the order was saved.
     *
     * @return the {@code sku}
     */
    public String getSku() {
        return sku;
    }

    /**
     * Returns the product's name when the order was saved.
     *
     * @return the {@code productName}
     */
    public String getProductName() {
        return productName;
    }

    /**
     * Returns the unit's name when the order was saved.
     *
     * @return the {@code unitName}
     */
    public String getUnitName() {
        return unitName;
    }

    /**
     * Returns the base units in one of the unit when the order was saved.
     *
     * @return the {@code unitBaseQty}
     */
    public long getUnitBaseQty() {
        return unitBaseQty;
    }

    /**
     * Returns how many of the unit are ordered.
     *
     * @return the {@code quantity}
     */
    public long getQuantity() {
        return quantity;
    }

    /**
     * Returns the quantity in base units.
     *
     * @return the {@code baseQuantity}
     */
    public long getBaseQuantity() {
        return baseQuantity;
    }

    /**
     * Returns the cost of one unit, VAT excluded.
     *
     * @return the {@code unitCostMinor} in kobo
     */
    public long getUnitCostMinor() {
        return unitCostMinor;
    }

    /**
     * Returns how VAT applies to the line.
     *
     * @return the {@code vatClass} as a {@code VatClass}
     */
    public VatClass getVatClass() {
        return VatClass.valueOf(vatClass);
    }

    /**
     * Returns the line's net amount.
     *
     * @return the {@code netMinor} in kobo
     */
    public long getNetMinor() {
        return netMinor;
    }

    /**
     * Returns the VAT on the line.
     *
     * @return the {@code vatMinor} in kobo
     */
    public long getVatMinor() {
        return vatMinor;
    }
}
