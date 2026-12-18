package com.crateo.inventory.api;

import com.crateo.platform.contracts.event.Topics;

/**
 * Constants of InventoryModule's public contract: its module name and the events it publishes.
 */
public final class InventoryApiConstants {

    /** The module's name: its topic names use it. */
    public static final String INVENTORY_MODULE = "inventory";

    /* ---------- Stock movement field names ---------- */
    public static final String FIELD_MOVEMENT_ID = "movementId";
    public static final String FIELD_PRODUCT_ID = "productId";
    public static final String FIELD_MOVEMENT_TYPE = "type";
    public static final String FIELD_BALANCE_AFTER = "balanceAfter";

    /* ---------- Events ---------- */
    /** Aggregate type of stock events; a product's stock at a location, {@code locationId:productId}, is the ID. */
    public static final String AGGREGATE_STOCK = "Stock";
    /** Separates the location from the product in a stock aggregate ID and Kafka key. */
    public static final String STOCK_KEY_SEPARATOR = ":";
    public static final String EVENT_STOCK_MOVEMENT_POSTED = "StockMovementPosted";
    public static final int STOCK_MOVEMENT_POSTED_VERSION = 1;
    /** {@code crateo.inventory.stock-movement-posted.v1}. */
    public static final String TOPIC_STOCK_MOVEMENT_POSTED =
            Topics.name(INVENTORY_MODULE, "stock-movement-posted", STOCK_MOVEMENT_POSTED_VERSION);

    /** Fewest location IDs one {@code ActiveLocationsQuery} may ask about. */
    public static final int MIN_LOCATION_IDS = 1;

    /** Most location IDs one {@code ActiveLocationsQuery} may ask about. */
    public static final int MAX_LOCATION_IDS = 100;

    /**
     * Not instantiable.
     */
    private InventoryApiConstants() {
    }
}
