package com.crateo.order.core.entity;

import static com.crateo.order.core.constant.PurchaseOrderConstants.ATTRIBUTE_PURCHASE_ORDER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_CANCELLED_AT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_NOTES;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_PO_NUMBER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_SENT_AT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_SUBTOTAL_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_SUPPLIER_NAME;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_TOTAL_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.COLUMN_VAT_MINOR;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_PO_CANNOT_CANCEL;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_PO_NOT_DRAFT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_DRAFT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_PO_NUMBER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_NOTES_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_PO_NUMBER_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.MAX_SUPPLIER_NAME_LENGTH;
import static com.crateo.order.core.constant.PurchaseOrderConstants.TABLE_PURCHASE_ORDER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.VERB_EDITED;
import static com.crateo.order.core.constant.PurchaseOrderConstants.VERB_SENT;
import static com.crateo.platform.contracts.money.MoneyConstants.CURRENCY_CODE_LENGTH;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_CURRENCY;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_STATUS;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.ResolvedLine;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.persistence.AuditedEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An order for goods placed with a supplier, mapped to {@code purchase_order}: a draft until it is sent, then final
 * apart from cancelling. It holds the supplier's name and the lines as they were when it was last saved, and the
 * totals worked out from them. The status is stored as the {@code PurchaseOrderStatus} name.
 */
@Entity
@Table(name = TABLE_PURCHASE_ORDER)
public class PurchaseOrder extends AuditedEntity {

    @Column(name = COLUMN_PO_NUMBER, nullable = false, updatable = false, length = MAX_PO_NUMBER_LENGTH)
    private String poNumber;

    @Column(name = COLUMN_SUPPLIER_ID, nullable = false)
    private UUID supplierId;

    @Column(name = COLUMN_SUPPLIER_NAME, nullable = false, length = MAX_SUPPLIER_NAME_LENGTH)
    private String supplierName;

    @Column(name = COLUMN_STATUS, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String status;

    @Column(name = COLUMN_CURRENCY, nullable = false, updatable = false, length = CURRENCY_CODE_LENGTH)
    private String currency;

    @Column(name = COLUMN_NOTES, length = MAX_NOTES_LENGTH)
    private @Nullable String notes;

    @Column(name = COLUMN_SUBTOTAL_MINOR, nullable = false)
    private long subtotalMinor;

    @Column(name = COLUMN_VAT_MINOR, nullable = false)
    private long vatMinor;

    @Column(name = COLUMN_TOTAL_MINOR, nullable = false)
    private long totalMinor;

    @Column(name = COLUMN_SENT_AT)
    private @Nullable Instant sentAt;

    @Column(name = COLUMN_CANCELLED_AT)
    private @Nullable Instant cancelledAt;

    @SuppressWarnings("FieldMayBeFinal")
    @OneToMany(mappedBy = ATTRIBUTE_PURCHASE_ORDER, cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseOrderLine> lines = new ArrayList<>();

    /**
     * Required by JPA.
     */
    protected PurchaseOrder() {
    }

    /**
     * Creates a draft with {@code draft}'s supplier, notes and lines, and its totals.
     *
     * @param id         the primary key (UUIDv7)
     * @param now        the creation time
     * @param createdBy  the user writing it
     * @param businessId the business, the tenant
     * @param poNumber   its number in the business, e.g. {@code PO-000001}
     * @param currency   the ISO 4217 code every amount is in
     * @param draft      the supplier, notes and lines
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when an argument is null or blank, or an amount
     *                         overflows
     */
    public PurchaseOrder(
            @NotNull UUID id,
            @NotNull Instant now,
            @NotNull UUID createdBy,
            @NotNull UUID businessId,
            @NotBlank String poNumber,
            @NotBlank String currency,
            @NotNull @Valid PurchaseOrderDraft draft
    ) {
        super(id, now, createdBy, businessId);
        Guards.requireNotBlank(poNumber, FIELD_PO_NUMBER);
        Guards.requireNotBlank(currency, FIELD_CURRENCY);
        this.poNumber = poNumber;
        this.currency = currency;
        this.status = PurchaseOrderStatus.DRAFT.name();
        applyDraft(draft);
    }

    /**
     * Replaces the supplier, notes and lines of a draft, and its totals; the version moves on when the change is
     * flushed.
     *
     * @param draft     the new supplier, notes and lines
     * @param updatedBy the user making the change
     * @param now       the change time
     * @throws CrateoException with {@code COMMON_CONFLICT} when the order is not a draft; with
     *                         {@code COMMON_VALIDATION_FAILED} when an argument is null or an amount overflows
     */
    public void replaceDraft(@NotNull @Valid PurchaseOrderDraft draft, @NotNull UUID updatedBy, @NotNull Instant now) {
        Guards.requireNonNull(draft, FIELD_DRAFT);
        requireDraft(VERB_EDITED);
        touch(updatedBy, now);
        applyDraft(draft);
    }

    /**
     * Sends the draft to the supplier; the version moves on when the change is flushed.
     *
     * @param updatedBy the user sending it
     * @param now       the send time
     * @throws CrateoException with {@code COMMON_CONFLICT} when the order is not a draft; with
     *                         {@code COMMON_VALIDATION_FAILED} when an argument is null
     */
    public void send(@NotNull UUID updatedBy, @NotNull Instant now) {
        requireDraft(VERB_SENT);
        touch(updatedBy, now);
        this.status = PurchaseOrderStatus.SENT.name();
        this.sentAt = now;
    }

    /**
     * Cancels a draft or sent order; the version moves on when the change is flushed.
     *
     * @param updatedBy the user cancelling it
     * @param now       the cancel time
     * @throws CrateoException with {@code COMMON_CONFLICT} when the order is neither a draft nor sent; with
     *                         {@code COMMON_VALIDATION_FAILED} when an argument is null
     */
    public void cancel(@NotNull UUID updatedBy, @NotNull Instant now) {
        PurchaseOrderStatus current = getStatus();
        if (current != PurchaseOrderStatus.DRAFT && current != PurchaseOrderStatus.SENT) {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_PO_CANNOT_CANCEL, getId(),
                    current));
        }
        touch(updatedBy, now);
        this.status = PurchaseOrderStatus.CANCELLED.name();
        this.cancelledAt = now;
    }

    /**
     * Checks that the order is still a draft.
     *
     * @param verb what the caller is about to do, for the message
     * @throws CrateoException with {@code COMMON_CONFLICT} when it is not
     */
    private void requireDraft(String verb) {
        if (getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_PO_NOT_DRAFT, getId(),
                    getStatus(), verb));
        }
    }

    /**
     * Sets the supplier and notes from {@code draft}, swaps in its lines, and recomputes the totals. O(n) in the line
     * count.
     *
     * @param draft the supplier, notes and lines
     */
    private void applyDraft(PurchaseOrderDraft draft) {
        Guards.requireNonNull(draft, FIELD_DRAFT);
        this.supplierId = draft.supplierId();
        this.supplierName = draft.supplierName();
        this.notes = draft.notes();
        lines.clear();
        int lineNo = 0;
        for (ResolvedLine line : draft.lines()) {
            lineNo = Math.incrementExact(lineNo);
            lines.add(new PurchaseOrderLine(Ids.newId(), this, lineNo, line));
        }
        this.subtotalMinor = lines.stream().mapToLong(PurchaseOrderLine::getNetMinor).reduce(0L, Math::addExact);
        this.vatMinor = lines.stream().mapToLong(PurchaseOrderLine::getVatMinor).reduce(0L, Math::addExact);
        this.totalMinor = Math.addExact(subtotalMinor, vatMinor);
    }

    /**
     * Returns the order's number in the business.
     *
     * @return the {@code poNumber}, e.g. {@code PO-000001}
     */
    public String getPoNumber() {
        return poNumber;
    }

    /**
     * Returns the supplier.
     *
     * @return the {@code supplierId}
     */
    public UUID getSupplierId() {
        return supplierId;
    }

    /**
     * Returns the supplier's name when the order was last saved.
     *
     * @return the {@code supplierName}
     */
    public String getSupplierName() {
        return supplierName;
    }

    /**
     * Returns where the order is in its life.
     *
     * @return the {@code status} as a {@code PurchaseOrderStatus}
     */
    public PurchaseOrderStatus getStatus() {
        return PurchaseOrderStatus.valueOf(status);
    }

    /**
     * Returns the currency every amount is in.
     *
     * @return the {@code currency}
     */
    public String getCurrency() {
        return currency;
    }

    /**
     * Returns the notes for the supplier.
     *
     * @return the {@code notes}, or {@code null} if none were given
     */
    public @Nullable String getNotes() {
        return notes;
    }

    /**
     * Returns the sum of the lines' net amounts.
     *
     * @return the {@code subtotalMinor} in kobo
     */
    public long getSubtotalMinor() {
        return subtotalMinor;
    }

    /**
     * Returns the sum of the lines' VAT.
     *
     * @return the {@code vatMinor} in kobo
     */
    public long getVatMinor() {
        return vatMinor;
    }

    /**
     * Returns the subtotal plus VAT.
     *
     * @return the {@code totalMinor} in kobo
     */
    public long getTotalMinor() {
        return totalMinor;
    }

    /**
     * Returns when the order was sent.
     *
     * @return the {@code sentAt}, or {@code null} until then
     */
    public @Nullable Instant getSentAt() {
        return sentAt;
    }

    /**
     * Returns when the order was cancelled.
     *
     * @return the {@code cancelledAt}, or {@code null} if it was not
     */
    public @Nullable Instant getCancelledAt() {
        return cancelledAt;
    }

    /**
     * Returns the lines in order.
     *
     * @return a copy of the lines sorted by line number
     */
    public List<PurchaseOrderLine> getLines() {
        return lines.stream().sorted(Comparator.comparingInt(PurchaseOrderLine::getLineNo)).toList();
    }
}
