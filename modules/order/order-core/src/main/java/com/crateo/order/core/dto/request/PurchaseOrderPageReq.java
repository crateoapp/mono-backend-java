package com.crateo.order.core.dto.request;

import com.crateo.order.core.enums.PurchaseOrderStatus;
import com.crateo.platform.core.web.CursorPageReq;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Query parameters of {@code GET /purchase-orders}: the page, and optionally the status, the supplier and the time
 * the order was created in.
 */
public class PurchaseOrderPageReq extends CursorPageReq {

    private @Nullable PurchaseOrderStatus status;
    private @Nullable UUID supplierId;
    private @Nullable Instant createdFrom;
    private @Nullable Instant createdBefore;

    /**
     * Returns the status to list.
     *
     * @return the {@code status}, or {@code null} for every status
     */
    public @Nullable PurchaseOrderStatus getStatus() {
        return status;
    }

    /**
     * Sets the status to list.
     *
     * @param status the status, or {@code null} for every status
     */
    public void setStatus(@Nullable PurchaseOrderStatus status) {
        this.status = status;
    }

    /**
     * Returns the supplier to list.
     *
     * @return the {@code supplierId}, or {@code null} for every supplier
     */
    public @Nullable UUID getSupplierId() {
        return supplierId;
    }

    /**
     * Sets the supplier to list.
     *
     * @param supplierId the supplier, or {@code null} for every supplier
     */
    public void setSupplierId(@Nullable UUID supplierId) {
        this.supplierId = supplierId;
    }

    /**
     * Returns the earliest creation time to list, inclusive.
     *
     * @return the {@code createdFrom}, or {@code null} for no lower limit
     */
    public @Nullable Instant getCreatedFrom() {
        return createdFrom;
    }

    /**
     * Sets the earliest creation time to list, as an ISO-8601 instant.
     *
     * @param createdFrom the time, or {@code null} for no lower limit
     */
    public void setCreatedFrom(@Nullable Instant createdFrom) {
        this.createdFrom = createdFrom;
    }

    /**
     * Returns the creation time orders must be before.
     *
     * @return the {@code createdBefore}, or {@code null} for no upper limit
     */
    public @Nullable Instant getCreatedBefore() {
        return createdBefore;
    }

    /**
     * Sets the creation time orders must be before, as an ISO-8601 instant.
     *
     * @param createdBefore the time, or {@code null} for no upper limit
     */
    public void setCreatedBefore(@Nullable Instant createdBefore) {
        this.createdBefore = createdBefore;
    }
}
