package com.crateo.order.core.model;

import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.enums.PurchaseOrderStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A purchase order as stored, without its lines, with the version a change must name and who created and last changed
 * it.
 *
 * @param id            the purchase order
 * @param poNumber      its number in the business, e.g. {@code PO-000001}
 * @param supplierId    the supplier
 * @param supplierName  the supplier's name when the order was last saved
 * @param status        where it is in its life
 * @param currency      the ISO 4217 code every amount is in
 * @param notes         the notes for the supplier, or {@code null}
 * @param subtotalMinor the lines' net amounts added up, in kobo
 * @param vatMinor      the lines' VAT added up, in kobo
 * @param totalMinor    the subtotal plus VAT, in kobo
 * @param sentAt        when it was sent, or {@code null} until then
 * @param cancelledAt   when it was cancelled, or {@code null} if it was not
 * @param version       the version a change must name
 * @param createdAt     when it was created
 * @param createdBy     the user who created it
 * @param updatedAt     when it was last changed
 * @param updatedBy     the user who last changed it, {@code null} until then
 */
public record StoredPurchaseOrder(
        @NotNull UUID id,
        @NotBlank String poNumber,
        @NotNull UUID supplierId,
        @NotBlank String supplierName,
        @NotNull PurchaseOrderStatus status,
        @NotBlank String currency,
        @Nullable String notes,
        long subtotalMinor,
        long vatMinor,
        long totalMinor,
        @Nullable Instant sentAt,
        @Nullable Instant cancelledAt,
        @Min(MIN_AGGREGATE_VERSION) long version,
        @NotNull Instant createdAt,
        @NotNull UUID createdBy,
        @NotNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Reads {@code order} as stored, without touching its lines.
     *
     * @param order the purchase order
     * @return its stored state
     */
    public static @NonNull StoredPurchaseOrder from(@NotNull PurchaseOrder order) {
        return new StoredPurchaseOrder(order.getId(), order.getPoNumber(), order.getSupplierId(),
                order.getSupplierName(), order.getStatus(), order.getCurrency(), order.getNotes(),
                order.getSubtotalMinor(), order.getVatMinor(), order.getTotalMinor(), order.getSentAt(),
                order.getCancelledAt(), order.getVersion(), order.getCreatedAt(), order.getCreatedBy(),
                order.getUpdatedAt(), order.getUpdatedBy());
    }
}
