package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.product.ProductConstants.COLUMN_PRODUCT_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_PRECISION;
import static com.crateo.inventory.core.constant.product.ProductConstants.COST_SCALE;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_ENTERED_QTY;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_ENTERED_UNIT_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.COLUMN_UNIT_COST;
import static com.crateo.inventory.core.constant.stock.StockConstants.NO_STOCK;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.ATTRIBUTE_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_QTY_BASE_RECEIVED;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_QTY_BASE_SENT;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_TRANSFER_ID;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_LINE;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_RECEIVED_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.TABLE_STOCK_TRANSFER_LINE;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;

import com.crateo.inventory.core.model.transfer.NewTransferLine;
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
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One product on a {@code StockTransfer}, mapped to {@code stock_transfer_line}: how much was sent, the cost it
 * travels at, and how much arrived. Created through {@code StockTransfer.addLine}.
 */
@Entity
@Table(name = TABLE_STOCK_TRANSFER_LINE)
public class StockTransferLine extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = COLUMN_TRANSFER_ID, nullable = false, updatable = false)
    private StockTransfer transfer;

    @Column(name = COLUMN_PRODUCT_ID, nullable = false, updatable = false)
    private UUID productId;

    @Column(name = COLUMN_ENTERED_UNIT_ID, nullable = false, updatable = false)
    private UUID enteredUnitId;

    @Column(name = COLUMN_ENTERED_QTY, nullable = false, updatable = false)
    private long enteredQty;

    @Column(name = COLUMN_QTY_BASE_SENT, nullable = false, updatable = false)
    private long qtyBaseSent;

    @Column(name = COLUMN_QTY_BASE_RECEIVED)
    private @Nullable Long qtyBaseReceived;

    @Column(name = COLUMN_UNIT_COST, nullable = false, updatable = false, precision = COST_PRECISION,
            scale = COST_SCALE)
    private BigDecimal unitCost;

    /**
     * Required by JPA.
     */
    protected StockTransferLine() {
    }

    /**
     * Creates a line of {@code transfer}, in its business; only {@code StockTransfer.addLine} calls this.
     *
     * @param id       the primary key (UUIDv7)
     * @param transfer the transfer it belongs to
     * @param line     the product, quantity and cost
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    StockTransferLine(@NotNull UUID id, @NotNull StockTransfer transfer, @NotNull @Valid NewTransferLine line) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(transfer, ATTRIBUTE_TRANSFER);
        Guards.requireNonNull(line, FIELD_LINE);
        this.id = id;
        this.businessId = transfer.getBusinessId();
        this.transfer = transfer;
        this.productId = line.productId();
        this.enteredUnitId = line.unitId();
        this.enteredQty = line.enteredQty();
        this.qtyBaseSent = line.qtyBase();
        this.unitCost = line.unitCost();
    }

    /**
     * Records how much of the line arrived; its transfer records the change.
     *
     * @param qtyBase the base units that arrived
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when it is
     *                                                             negative or more than was sent
     */
    void receive(long qtyBase) {
        Guards.requireBetween(qtyBase, NO_STOCK, qtyBaseSent, FIELD_RECEIVED_QTY);
        this.qtyBaseReceived = qtyBase;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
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
     * Returns the unit the quantity was entered in.
     *
     * @return the {@code enteredUnitId}
     */
    public UUID getEnteredUnitId() {
        return enteredUnitId;
    }

    /**
     * Returns how many of that unit were sent.
     *
     * @return the {@code enteredQty}
     */
    public long getEnteredQty() {
        return enteredQty;
    }

    /**
     * Returns how much was sent, in base units.
     *
     * @return the {@code qtyBaseSent}
     */
    public long getQtyBaseSent() {
        return qtyBaseSent;
    }

    /**
     * Returns how much arrived, in base units.
     *
     * @return the {@code qtyBaseReceived}, or {@code null} while the transfer is in transit
     */
    public @Nullable Long getQtyBaseReceived() {
        return qtyBaseReceived;
    }

    /**
     * Returns how much did not arrive, in base units.
     *
     * @return what was sent less what arrived; zero while the transfer is in transit or when all arrived
     */
    public long getQtyBaseLost() {
        return qtyBaseSent - Objects.requireNonNullElse(qtyBaseReceived, qtyBaseSent);
    }

    /**
     * Returns the value of one base unit the line travels at, in kobo.
     *
     * @return the {@code unitCost}
     */
    public BigDecimal getUnitCost() {
        return unitCost;
    }
}
