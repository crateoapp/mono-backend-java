package com.crateo.inventory.core.constant;

/**
 * Constants shared across the inventory module: its persistence wiring (names prefixed {@code INVENTORY_} so they
 * never clash with another module's or the platform's when statically imported), its adapter selection, and the
 * columns several inventory tables share. Feature constants live next to their feature, e.g.
 * {@code LocationConstants}.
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
    public static final String MODE_LOCAL = "local";

    /* ---------- Columns shared by several inventory tables ---------- */
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_BUSINESS_ID = "business_id";
    public static final String COLUMN_CREATED_BY = "created_by";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";
    public static final String COLUMN_VERSION = "version";
    /** Length of a {@code VARCHAR(64)} enum-name column such as {@code location.type}. */
    public static final int ENUM_COLUMN_LENGTH = 64;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_ID = "id";
    public static final String FIELD_CREATED_BY = "createdBy";
    public static final String FIELD_NOW = "now";

    /**
     * Not instantiable.
     */
    private InventoryConstants() {
    }
}
