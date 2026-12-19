package com.crateo.inventory.core.constant.transfer;

/**
 * Constants for stock transfers: limits, the {@code stock_transfer} and {@code stock_transfer_line} tables and their
 * columns, field names, messages and the idempotent operations.
 */
public final class TransferConstants {

    /* ---------- Limits ---------- */
    /** Most lines one transfer, or one list of short-received lines, may carry. */
    public static final int MAX_TRANSFER_LINES = 100;
    /** Longest note allowed, the size of {@code stock_transfer.note}. */
    public static final int MAX_NOTE_LENGTH = 255;
    /** Fewest units a short-received line may have received. */
    public static final long MIN_RECEIVED_QTY = 0L;

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_STOCK_TRANSFER = "stock_transfer";
    public static final String TABLE_STOCK_TRANSFER_LINE = "stock_transfer_line";
    public static final String COLUMN_FROM_LOCATION_ID = "from_location_id";
    public static final String COLUMN_TO_LOCATION_ID = "to_location_id";
    public static final String COLUMN_NOTE = "note";
    public static final String COLUMN_SENT_BY = "sent_by";
    public static final String COLUMN_SENT_AT = "sent_at";
    public static final String COLUMN_RECEIVED_BY = "received_by";
    public static final String COLUMN_RECEIVED_AT = "received_at";
    public static final String COLUMN_TRANSFER_ID = "transfer_id";
    public static final String COLUMN_QTY_BASE_SENT = "qty_base_sent";
    public static final String COLUMN_QTY_BASE_RECEIVED = "qty_base_received";
    /** The {@code StockTransferLine} attribute that points back at its transfer. */
    public static final String ATTRIBUTE_TRANSFER = "transfer";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_NOTE = "note";
    public static final String FIELD_LINE = "line";
    public static final String FIELD_RECEIVED_QTY = "receivedQty";

    /* ---------- Messages (String.format) ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for a transfer the location is not part of. */
    public static final String DETAIL_TRANSFER_NOT_FOUND = "Transfer %s was not found at location %s";
    /** Detail of the {@code COMMON_CONFLICT} error for a transfer that is not in transit. */
    public static final String DETAIL_TRANSFER_NOT_SENT = "Transfer %s is %s, not in transit";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a transfer from a location to itself. */
    public static final String DETAIL_SAME_LOCATION = "A transfer needs two different locations; %s is both";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a received line the transfer does not carry. */
    public static final String DETAIL_NOT_ON_TRANSFER = "Product %s is not on transfer %s";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for more received than sent. */
    public static final String DETAIL_OVER_RECEIVED = "Cannot receive %d of product %s; only %d were sent";
    /** The reason of the write-off for stock that did not arrive. */
    public static final String REASON_TRANSIT_LOSS = "Transit loss";

    /* ---------- Idempotent operations ---------- */
    public static final String OPERATION_SEND_TRANSFER = "inventory.send-stock-transfer";
    public static final String OPERATION_RECEIVE_TRANSFER = "inventory.receive-stock-transfer";

    /**
     * Not instantiable.
     */
    private TransferConstants() {
    }
}
