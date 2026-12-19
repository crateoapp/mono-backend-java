package com.crateo.order.core.dto.response;

import com.crateo.order.core.model.StoredPurchaseOrderDetail;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * A purchase order with its lines.
 *
 * @param order the purchase order
 * @param lines its lines, by line number
 */
public record PurchaseOrderDetailRes(@NonNull PurchaseOrderRes order, @NonNull List<PurchaseOrderLineRes> lines) {

    /**
     * Returns the response for {@code stored}.
     *
     * @param stored the stored order and lines
     * @return the response
     */
    public static @NonNull PurchaseOrderDetailRes from(@NonNull StoredPurchaseOrderDetail stored) {
        return new PurchaseOrderDetailRes(PurchaseOrderRes.from(stored.order()),
                stored.lines().stream().map(PurchaseOrderLineRes::from).toList());
    }
}
