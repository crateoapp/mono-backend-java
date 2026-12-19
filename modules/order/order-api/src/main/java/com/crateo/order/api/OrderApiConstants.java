package com.crateo.order.api;

import com.crateo.platform.contracts.event.Topics;

/**
 * Constants of OrderModule's public contract: its module name and the events it publishes.
 */
public final class OrderApiConstants {

    /** The module's name: its persistence wiring, route prefix and topic names all use it. */
    public static final String ORDER_MODULE = "order";

    /* ---------- Purchase order field names ---------- */
    public static final String FIELD_PURCHASE_ORDER_ID = "purchaseOrderId";
    public static final String FIELD_PO_NUMBER = "poNumber";
    public static final String FIELD_SUPPLIER_ID = "supplierId";
    public static final String FIELD_TOTAL = "total";

    /* ---------- Events ---------- */
    /** Aggregate type of every purchase order event; the purchase order's ID is the aggregate ID and the Kafka key. */
    public static final String AGGREGATE_PURCHASE_ORDER = "PurchaseOrder";
    public static final String EVENT_PURCHASE_ORDER_SENT = "PurchaseOrderSent";
    public static final int PURCHASE_ORDER_SENT_VERSION = 1;
    /** {@code crateo.order.purchase-order-sent.v1}. */
    public static final String TOPIC_PURCHASE_ORDER_SENT =
            Topics.name(ORDER_MODULE, "purchase-order-sent", PURCHASE_ORDER_SENT_VERSION);
    public static final String EVENT_PURCHASE_ORDER_CANCELLED = "PurchaseOrderCancelled";
    public static final int PURCHASE_ORDER_CANCELLED_VERSION = 1;
    /** {@code crateo.order.purchase-order-cancelled.v1}. */
    public static final String TOPIC_PURCHASE_ORDER_CANCELLED =
            Topics.name(ORDER_MODULE, "purchase-order-cancelled", PURCHASE_ORDER_CANCELLED_VERSION);

    /**
     * Not instantiable.
     */
    private OrderApiConstants() {
    }
}
