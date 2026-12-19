package com.crateo.inventory.core.enums;

/**
 * Where a stock transfer stands (PRD M4); stored in {@code stock_transfer.status} as its name.
 */
public enum TransferStatus {

    /** Sent from the source location and in transit. */
    SENT,

    /** Received at the destination location. */
    RECEIVED
}
