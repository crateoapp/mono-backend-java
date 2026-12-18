package com.crateo.inventory.core.constant.stock;

/**
 * Constants for the stock ledger: limits, the {@code stock_balance} and {@code stock_movement} tables and their
 * columns, field names, messages and the idempotent operations that post movements.
 */
public final class StockConstants {

    /* ---------- Limits ---------- */
    /** Most lines one opening-stock request may carry. */
    public static final int MAX_OPENING_LINES = 100;
    /** Longest reason allowed, the size of {@code stock_movement.reason}. */
    public static final int MAX_REASON_LENGTH = 255;
    /** Fewest units one line moves; a signed adjustment may also go down to the negative of {@code MAX_QTY}. */
    public static final long MIN_QTY = 1L;
    /** Most units of one unit a line moves. */
    public static final long MAX_QTY = 1_000_000_000L;
    /** Most base units one movement moves, so no balance can overflow a {@code BIGINT}. */
    public static final long MAX_BASE_QTY = 1_000_000_000_000L;
    /** The smallest on-hand a balance may hold. */
    public static final long NO_STOCK = 0L;

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_STOCK_BALANCE = "stock_balance";
    public static final String TABLE_STOCK_MOVEMENT = "stock_movement";
    public static final String COLUMN_LOCATION_ID = "location_id";
    public static final String COLUMN_ON_HAND = "on_hand";
    public static final String COLUMN_RESERVED = "reserved";
    public static final String COLUMN_QTY_BASE = "qty_base";
    public static final String COLUMN_ENTERED_UNIT_ID = "entered_unit_id";
    public static final String COLUMN_ENTERED_QTY = "entered_qty";
    public static final String COLUMN_UNIT_COST = "unit_cost";
    public static final String COLUMN_REASON = "reason";
    public static final String COLUMN_REVERSES_ID = "reverses_id";
    public static final String COLUMN_SOURCE_TYPE = "source_type";
    public static final String COLUMN_SOURCE_ID = "source_id";
    public static final String COLUMN_BALANCE_AFTER = "balance_after";
    public static final String COLUMN_IDEMPOTENCY_KEY = "idempotency_key";
    /** Unique index refusing a second balance for a product at a location. */
    public static final String UX_STOCK_BALANCE_LOCATION_PRODUCT = "ux_stock_balance_location_product";
    /** Unique index refusing a second reversal of one movement. */
    public static final String UX_STOCK_MOVEMENT_REVERSES = "ux_stock_movement_reverses";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_QTY = "qty";
    public static final String FIELD_UNIT_COST = "unitCost";
    public static final String FIELD_REASON = "reason";
    public static final String FIELD_LINES = "lines";
    public static final String FIELD_DRAFTS = "drafts";
    public static final String FIELD_DRAFT = "draft";
    public static final String FIELD_REQUEST = "request";
    public static final String FIELD_ON_HAND = "onHand";
    public static final String FIELD_SOURCE_TYPE = "sourceType";
    public static final String FIELD_SOURCE_ID = "sourceId";

    /* ---------- Messages (String.format) ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for a location that is missing or inactive. */
    public static final String DETAIL_LOCATION_NOT_ACTIVE = "Location %s was not found or is not active";
    /** Detail of the {@code COMMON_NOT_FOUND} error for a unit the product lacks or no longer uses. */
    public static final String DETAIL_UNIT_NOT_ACTIVE = "Product %s has no active unit %s";
    /** Detail of the {@code COMMON_CONFLICT} error for stock that would go below zero. */
    public static final String DETAIL_INSUFFICIENT_STOCK =
            "Only %d available of product %s at location %s; %d more needed";
    /** Detail of the {@code COMMON_CONFLICT} error for opening stock of a product that already has stock history. */
    public static final String DETAIL_STOCK_HISTORY_EXISTS =
            "Product %s already has stock history at location %s; use an adjustment instead of opening stock";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a product on two lines. */
    public static final String DETAIL_PRODUCT_REPEATED = "Each product may be on one line only; %s is repeated";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a posting that reverses more than one movement. */
    public static final String DETAIL_ONE_REVERSAL_ONLY = "A posting may reverse one movement only";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a quantity of zero. */
    public static final String DETAIL_ZERO_QTY = "The quantity must not be zero";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a quantity too large to hold. */
    public static final String DETAIL_QTY_TOO_LARGE = "The quantity of product %s is too large";
    /** Detail of the {@code COMMON_NOT_FOUND} error for a movement the location lacks. */
    public static final String DETAIL_MOVEMENT_NOT_FOUND = "Stock movement %s was not found at location %s";
    /** Detail of the {@code COMMON_CONFLICT} error for a movement that is not an adjustment or a write-off. */
    public static final String DETAIL_NOT_REVERSIBLE = "Only an adjustment or a write-off can be reversed, not %s";
    /** Detail of the {@code COMMON_CONFLICT} error for a movement reversed already. */
    public static final String DETAIL_ALREADY_REVERSED = "Stock movement %s was already reversed";
    /** Detail of the {@code COMMON_CONFLICT} error when another request created the balance first. */
    public static final String DETAIL_BALANCE_BUSY =
            "Stock at location %s is being updated by another request; try again";

    /* ---------- Idempotent operations ---------- */
    public static final String OPERATION_POST_OPENING = "inventory.post-opening-stock";
    public static final String OPERATION_POST_ADJUSTMENT = "inventory.post-stock-adjustment";
    public static final String OPERATION_POST_WRITE_OFF = "inventory.post-stock-write-off";
    public static final String OPERATION_REVERSE_MOVEMENT = "inventory.reverse-stock-movement";

    /**
     * Not instantiable.
     */
    private StockConstants() {
    }
}
