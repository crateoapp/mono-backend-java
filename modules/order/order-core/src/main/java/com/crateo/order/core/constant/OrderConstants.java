package com.crateo.order.core.constant;

/**
 * Constants shared across the order module: its persistence wiring (names prefixed {@code ORDER_} so they never clash
 * with another module's or the platform's when statically imported). The module name {@code ORDER_MODULE} is in
 * {@code OrderApiConstants}, columns every module's tables share in {@code PersistenceConstants}. Feature constants
 * live next to their feature, e.g. {@code PurchaseOrderConstants}.
 */
public final class OrderConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String ORDER_CORE_PACKAGE = "com.crateo.order.core";
    public static final String ORDER_DATA_SOURCE = "orderDataSource";
    public static final String ORDER_LIQUIBASE = "orderLiquibase";
    public static final String ORDER_ENTITY_MANAGER_FACTORY = "orderEntityManagerFactory";
    public static final String ORDER_TRANSACTION_MANAGER = "orderTransactionManager";
    public static final String ORDER_OUTBOX_WRITER = "orderOutboxWriter";
    public static final String ORDER_PROCESSED_EVENTS = "orderProcessedEvents";
    public static final String ORDER_COMMAND_IDEMPOTENCY = "orderCommandIdempotency";

    /**
     * Not instantiable.
     */
    private OrderConstants() {
    }
}
