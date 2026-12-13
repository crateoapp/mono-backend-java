package com.crateo.customer.core.constant;

/**
 * Constants shared across the customer module: its persistence wiring (names prefixed {@code CUSTOMER_} so they never
 * clash with another module's or the platform's when statically imported) and its adapter selection. The module name
 * {@code CUSTOMER_MODULE} is in {@code CustomerApiConstants}, columns every module's tables share in
 * {@code PersistenceConstants}, {@code MODE_LOCAL} in {@code CoreConstants}. Feature constants live next to their
 * feature, e.g. {@code BusinessConstants}.
 */
public final class CustomerConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String CUSTOMER_CORE_PACKAGE = "com.crateo.customer.core";
    public static final String CUSTOMER_DATA_SOURCE = "customerDataSource";
    public static final String CUSTOMER_LIQUIBASE = "customerLiquibase";
    public static final String CUSTOMER_ENTITY_MANAGER_FACTORY = "customerEntityManagerFactory";
    public static final String CUSTOMER_TRANSACTION_MANAGER = "customerTransactionManager";
    public static final String CUSTOMER_OUTBOX_WRITER = "customerOutboxWriter";
    public static final String CUSTOMER_PROCESSED_EVENTS = "customerProcessedEvents";
    public static final String CUSTOMER_COMMAND_IDEMPOTENCY = "customerCommandIdempotency";

    /* ---------- Adapter selection ---------- */
    /** Selects the customer module's port adapters; {@code local} (the default) runs them in this process. */
    public static final String CUSTOMER_MODE_PROPERTY = "crateo.modules.customer.mode";

    /**
     * Not instantiable.
     */
    private CustomerConstants() {
    }
}
