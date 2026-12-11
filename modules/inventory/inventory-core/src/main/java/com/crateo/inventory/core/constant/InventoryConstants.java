package com.crateo.inventory.core.constant;

/**
 * Constants shared across the inventory module: its persistence wiring (names prefixed {@code INVENTORY_} so they
 * never clash with another module's or the platform's when statically imported) and its adapter selection. Columns
 * every module's tables share are in {@code PersistenceConstants}, {@code MODE_LOCAL} in {@code CoreConstants}.
 * Feature constants live next to their feature, e.g. {@code LocationConstants}.
 */
public final class InventoryConstants {

    /* ---------- Persistence wiring ---------- */
    public static final String INVENTORY_MODULE = "inventory";
    public static final String INVENTORY_CORE_PACKAGE = "com.crateo.inventory.core";
    public static final String INVENTORY_DATA_SOURCE = "inventoryDataSource";
    public static final String INVENTORY_LIQUIBASE = "inventoryLiquibase";
    public static final String INVENTORY_ENTITY_MANAGER_FACTORY = "inventoryEntityManagerFactory";
    public static final String INVENTORY_TRANSACTION_MANAGER = "inventoryTransactionManager";
    public static final String INVENTORY_OUTBOX_WRITER = "inventoryOutboxWriter";
    public static final String INVENTORY_PROCESSED_EVENTS = "inventoryProcessedEvents";
    public static final String INVENTORY_COMMAND_IDEMPOTENCY = "inventoryCommandIdempotency";

    /* ---------- Adapter selection ---------- */
    /** Selects the inventory module's port adapters; {@code local} (the default) runs them in this process. */
    public static final String INVENTORY_MODE_PROPERTY = "crateo.modules.inventory.mode";

    /**
     * Not instantiable.
     */
    private InventoryConstants() {
    }
}
