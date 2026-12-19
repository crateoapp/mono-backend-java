package com.crateo.order.core.model;

import com.crateo.order.core.entity.PurchaseOrder;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * A purchase order with its lines, as stored. Also the result a create stores for its idempotency key.
 *
 * @param order the purchase order
 * @param lines its lines, by line number
 */
public record StoredPurchaseOrderDetail(@NonNull StoredPurchaseOrder order,
                                        @NonNull List<StoredPurchaseOrderLine> lines) {

    /**
     * Returns the stored form of {@code order} and its lines, by line number. O(n log n) in the line count.
     *
     * @param order the purchase order, with its lines loaded
     * @return the order and its lines as plain values
     */
    public static @NonNull StoredPurchaseOrderDetail from(@NotNull PurchaseOrder order) {
        return new StoredPurchaseOrderDetail(StoredPurchaseOrder.from(order),
                order.getLines().stream().map(StoredPurchaseOrderLine::from).toList());
    }
}
