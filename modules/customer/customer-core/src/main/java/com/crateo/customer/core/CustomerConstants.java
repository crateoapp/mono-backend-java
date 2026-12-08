package com.crateo.customer.core;

/**
 * Constants private to the customer module. Names carry the {@code CUSTOMER_} prefix so they never clash with
 * another module's or the platform's when statically imported.
 */
public final class CustomerConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String CUSTOMER_MODULE = "customer";
    public static final String CUSTOMER_CORE_PACKAGE = "com.crateo.customer.core";
    public static final String CUSTOMER_DATA_SOURCE = "customerDataSource";
    public static final String CUSTOMER_LIQUIBASE = "customerLiquibase";
    public static final String CUSTOMER_ENTITY_MANAGER_FACTORY = "customerEntityManagerFactory";
    public static final String CUSTOMER_TRANSACTION_MANAGER = "customerTransactionManager";
    public static final String CUSTOMER_OUTBOX_WRITER = "customerOutboxWriter";
    public static final String CUSTOMER_PROCESSED_EVENTS = "customerProcessedEvents";
    public static final String CUSTOMER_COMMAND_IDEMPOTENCY = "customerCommandIdempotency";

    /**
     * Not instantiable.
     */
    private CustomerConstants() {
    }
}
