package com.crateo.order.core.enums;

/**
 * Where a purchase order is in its life: written, sent to the supplier, or cancelled. Receiving adds the partly
 * received and received states.
 */
public enum PurchaseOrderStatus {

    /** Being written; its lines and supplier can still change. */
    DRAFT,

    /** Sent to the supplier; no longer editable. */
    SENT,

    /** Cancelled from {@code DRAFT} or {@code SENT}; final. */
    CANCELLED
}
