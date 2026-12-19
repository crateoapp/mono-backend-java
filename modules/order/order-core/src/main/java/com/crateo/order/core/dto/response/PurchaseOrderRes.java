package com.crateo.order.core.dto.response;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.order.core.model.StoredPurchaseOrder;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A purchase order in the bodies of the {@code /purchase-orders} routes, without its lines. Amounts are in kobo. The
 * users are AuthModule user IDs; the client resolves their names from the member list.
 *
 * @param id            the purchase order
 * @param poNumber      its number in the business, e.g. {@code PO-000001}
 * @param supplierId    the supplier
 * @param supplierName  the supplier's name when the order was last saved
 * @param status        where it is in its life
 * @param currency      the ISO 4217 code every amount is in
 * @param notes         the notes for the supplier, or {@code null}
 * @param subtotalMinor the lines' net amounts added up
 * @param vatMinor      the lines' VAT added up
 * @param totalMinor    the subtotal plus VAT
 * @param sentAt        when it was sent, or {@code null} until then
 * @param cancelledAt   when it was cancelled, or {@code null} if it was not
 * @param version       the version the next change must name
 * @param createdAt     when it was created
 * @param createdBy     the user who created it
 * @param updatedAt     when it was last changed
 * @param updatedBy     the user who last changed it, {@code null} until then
 */
public record PurchaseOrderRes(
        @NonNull UUID id,
        @NonNull String poNumber,
        @NonNull UUID supplierId,
        @NonNull String supplierName,
        @NonNull PurchaseOrderStatus status,
        @NonNull String currency,
        @Nullable String notes,
        long subtotalMinor,
        long vatMinor,
        long totalMinor,
        @Nullable Instant sentAt,
        @Nullable Instant cancelledAt,
        long version,
        @NonNull Instant createdAt,
        @NonNull UUID createdBy,
        @NonNull Instant updatedAt,
        @Nullable UUID updatedBy
) {

    /**
     * Returns the response for {@code stored}.
     *
     * @param stored the stored order
     * @return the response
     */
    public static @NonNull PurchaseOrderRes from(@NonNull StoredPurchaseOrder stored) {
        return new PurchaseOrderRes(stored.id(), stored.poNumber(), stored.supplierId(), stored.supplierName(),
                stored.status(), stored.currency(), stored.notes(), stored.subtotalMinor(), stored.vatMinor(),
                stored.totalMinor(), stored.sentAt(), stored.cancelledAt(), stored.version(), stored.createdAt(),
                stored.createdBy(), stored.updatedAt(), stored.updatedBy());
    }
}
