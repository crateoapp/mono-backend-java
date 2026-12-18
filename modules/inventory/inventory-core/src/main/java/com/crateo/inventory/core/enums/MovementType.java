package com.crateo.inventory.core.enums;

/**
 * What a stock movement is, stored as its name in {@code stock_movement.type}. Receipts, sales and transfers join it
 * as their modules arrive.
 */
public enum MovementType {

    /** The first count of a product at a location. */
    OPENING,

    /** A correction found by counting, up or down. */
    ADJUSTMENT,

    /** Stock taken out because it was damaged, expired or lost. */
    WRITE_OFF,

    /** Undoes an adjustment or a write-off. */
    REVERSAL,

    /** Stock sent to another location; it is in transit until that location receives it. */
    TRANSFER_OUT,

    /** Stock received from another location. */
    TRANSFER_IN
}
