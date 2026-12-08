package com.crateo.order.core;

/**
 * Constants private to the order module. Names carry the {@code ORDER_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class OrderConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String ORDER_MODULE = "order";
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
