package com.crateo.customer.core.constant;

/**
 * Constants shared across the customer module: its persistence wiring (names prefixed {@code CUSTOMER_} so they never
 * clash with another module's or the platform's when statically imported) and the columns several customer tables
 * share. Feature constants live next to their feature, e.g. {@code BusinessConstants}.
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

    /* ---------- Adapter selection ---------- */
    /** Selects the customer module's port adapters; {@code local} (the default) runs them in this process. */
    public static final String CUSTOMER_MODE_PROPERTY = "crateo.modules.customer.mode";
    public static final String MODE_LOCAL = "local";

    /* ---------- Columns shared by several customer tables ---------- */
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_CREATED_BY = "created_by";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";
    public static final String COLUMN_VERSION = "version";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ID = "id";
    public static final String FIELD_CREATED_BY = "createdBy";
    public static final String FIELD_NOW = "now";

    /**
     * Not instantiable.
     */
    private CustomerConstants() {
    }
}
