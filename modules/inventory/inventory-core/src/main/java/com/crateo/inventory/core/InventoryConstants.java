package com.crateo.inventory.core;

/**
 * Constants private to the inventory module. Names carry the {@code INVENTORY_} prefix so they never clash with
 * another module's or the platform's when statically imported.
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

    /**
     * Not instantiable.
     */
    private InventoryConstants() {
    }
}
