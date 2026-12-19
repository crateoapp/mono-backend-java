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

    /* ---------- Transfer events ---------- */
    public static final String FIELD_TRANSFER_ID = "transferId";
    public static final String FIELD_FROM_LOCATION_ID = "fromLocationId";
    public static final String FIELD_TO_LOCATION_ID = "toLocationId";
    public static final String FIELD_LINE_COUNT = "lineCount";
    public static final String FIELD_LINES_WITH_LOSS = "linesWithLoss";
    /** Aggregate type of transfer events; the transfer's ID is the aggregate ID. */
    public static final String AGGREGATE_TRANSFER = "Transfer";
    public static final String EVENT_TRANSFER_SENT = "TransferSent";
    public static final int TRANSFER_SENT_VERSION = 1;
    /** {@code crateo.inventory.transfer-sent.v1}. */
    public static final String TOPIC_TRANSFER_SENT =
            Topics.name(INVENTORY_MODULE, "transfer-sent", TRANSFER_SENT_VERSION);
    public static final String EVENT_TRANSFER_RECEIVED = "TransferReceived";
    public static final int TRANSFER_RECEIVED_VERSION = 1;
    /** {@code crateo.inventory.transfer-received.v1}. */
    public static final String TOPIC_TRANSFER_RECEIVED =
            Topics.name(INVENTORY_MODULE, "transfer-received", TRANSFER_RECEIVED_VERSION);

    /* ---------- Product lookup ---------- */
    /** Fewest product IDs one {@code ProductsQuery} may ask about. */
    public static final int MIN_PRODUCT_IDS = 1;
    /** Most product IDs one {@code ProductsQuery} may ask about; it looks IDs up rather than listing. */
    public static final int MAX_PRODUCT_IDS = 100;
    public static final String FIELD_PRODUCT_IDS = "productIds";
    public static final String FIELD_PRODUCTS = "products";
    public static final String FIELD_UNITS = "units";
    public static final String FIELD_UNIT_ID = "unitId";
    public static final String FIELD_SKU = "sku";
    public static final String FIELD_VAT_CLASS = "vatClass";
    public static final String FIELD_BASE_QTY = "baseQty";
    /** Fewest base units a pack unit holds; the base unit holds exactly 1. */
    public static final long MIN_BASE_QTY = 1L;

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
