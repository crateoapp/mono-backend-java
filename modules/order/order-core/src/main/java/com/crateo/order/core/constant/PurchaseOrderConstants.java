package com.crateo.order.core.constant;

/**
 * Constants for purchase orders: the {@code purchase_order} tables and their columns, limits, number format, field
 * names, operation names and messages.
 */
public final class PurchaseOrderConstants {

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_PURCHASE_ORDER = "purchase_order";
    public static final String TABLE_PURCHASE_ORDER_LINE = "purchase_order_line";
    public static final String COLUMN_PO_NUMBER = "po_number";
    public static final String COLUMN_SUPPLIER_ID = "supplier_id";
    public static final String COLUMN_SUPPLIER_NAME = "supplier_name";
    public static final String COLUMN_NOTES = "notes";
    public static final String COLUMN_SUBTOTAL_MINOR = "subtotal_minor";
    public static final String COLUMN_VAT_MINOR = "vat_minor";
    public static final String COLUMN_TOTAL_MINOR = "total_minor";
    public static final String COLUMN_SENT_AT = "sent_at";
    public static final String COLUMN_CANCELLED_AT = "cancelled_at";
    public static final String COLUMN_PURCHASE_ORDER_ID = "purchase_order_id";
    public static final String COLUMN_LINE_NO = "line_no";
    public static final String COLUMN_PRODUCT_ID = "product_id";
    public static final String COLUMN_UNIT_ID = "unit_id";
    public static final String COLUMN_SKU = "sku";
    public static final String COLUMN_PRODUCT_NAME = "product_name";
    public static final String COLUMN_UNIT_NAME = "unit_name";
    public static final String COLUMN_UNIT_BASE_QTY = "unit_base_qty";
    public static final String COLUMN_QUANTITY = "quantity";
    public static final String COLUMN_BASE_QUANTITY = "base_quantity";
    public static final String COLUMN_UNIT_COST_MINOR = "unit_cost_minor";
    public static final String COLUMN_VAT_CLASS = "vat_class";
    public static final String COLUMN_NET_MINOR = "net_minor";
    public static final String COLUMN_LAST_NUMBER = "last_number";
    public static final String TABLE_PURCHASE_ORDER_COUNTER = "purchase_order_counter";

    /* ---------- Entity attributes (JPA names used in queries and specifications) ---------- */
    public static final String ATTRIBUTE_PURCHASE_ORDER = "purchaseOrder";
    public static final String ATTRIBUTE_STATUS = "status";
    public static final String ATTRIBUTE_SUPPLIER_ID = "supplierId";
    public static final String ATTRIBUTE_CREATED_AT = "createdAt";

    /* ---------- Limits and formats ---------- */
    public static final int MAX_PO_NUMBER_LENGTH = 20;
    public static final int MAX_SUPPLIER_NAME_LENGTH = 200;
    public static final int MAX_NOTES_LENGTH = 1000;
    public static final int MAX_SKU_LENGTH = 64;
    public static final int MAX_PRODUCT_NAME_LENGTH = 150;
    public static final int MAX_UNIT_NAME_LENGTH = 30;
    /** Most lines one purchase order may hold; equals the most products one product lookup may ask about. */
    public static final int MAX_LINES = 100;
    public static final int MIN_LINES = 1;
    public static final long MIN_QUANTITY = 1L;
    /** Fewest base units a unit holds; the base unit holds exactly 1. */
    public static final long MIN_UNIT_BASE_QTY = 1L;
    /** Most pack units of one product on one line; with {@code MAX_UNIT_COST_MINOR} it keeps every total in a long. */
    public static final long MAX_QUANTITY = 1_000_000L;
    public static final long MIN_UNIT_COST_MINOR = 1L;
    /** Most kobo one pack unit may cost on an order, ₦100 million. */
    public static final long MAX_UNIT_COST_MINOR = 10_000_000_000L;
    /** The number of a business's {@code n}th purchase order, e.g. {@code PO-000001}. */
    public static final String PO_NUMBER_FORMAT = "PO-%06d";
    /** Fraction digits of a rounded VAT amount in kobo: none, since a kobo is the smallest unit. */
    public static final int KOBO_SCALE = 0;

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_PURCHASE_ORDER_ID = "purchaseOrderId";
    public static final String FIELD_SUPPLIER_ID = "supplierId";
    public static final String FIELD_SUPPLIER_NAME = "supplierName";
    public static final String FIELD_DRAFT = "draft";
    public static final String FIELD_LINES = "lines";
    public static final String FIELD_LINE = "line";
    public static final String FIELD_PRODUCT_ID = "productId";
    public static final String FIELD_UNIT_ID = "unitId";
    public static final String FIELD_QUANTITY = "quantity";
    public static final String FIELD_UNIT_COST_MINOR = "unitCostMinor";
    public static final String FIELD_VAT_CLASS = "vatClass";
    public static final String FIELD_PO_NUMBER = "poNumber";
    public static final String FIELD_STATUS = "status";
    public static final String FIELD_QUERY = "query";
    public static final String FIELD_SKU = "sku";
    public static final String FIELD_PRODUCT_NAME = "productName";
    public static final String FIELD_UNIT_NAME = "unitName";
    public static final String FIELD_UNIT_BASE_QTY = "unitBaseQty";

    /* ---------- Number counter SQL ---------- */
    /**
     * Takes the business's next purchase order number in one statement: inserts the counter at 1, or adds 1 to it,
     * and remembers the new value on the connection for {@code SELECT_LAST_NUMBER_SQL}. The row lock it takes is held
     * until the creating transaction commits, so two creates never get the same number and a rollback leaves no gap.
     */
    public static final String NEXT_NUMBER_SQL = """
            INSERT INTO purchase_order_counter (business_id, last_number)
            VALUES (?, LAST_INSERT_ID(1))
            ON DUPLICATE KEY UPDATE last_number = LAST_INSERT_ID(last_number + 1)
        """;
    /** Position of the business ID in {@code NEXT_NUMBER_SQL}, counted from 1. */
    public static final int BUSINESS_ID_PARAMETER = 1;
    /** Reads the value {@code NEXT_NUMBER_SQL} left on this connection. */
    public static final String SELECT_LAST_NUMBER_SQL = "SELECT LAST_INSERT_ID()";

    /* ---------- Operations (idempotency) ---------- */
    public static final String OPERATION_CREATE_PURCHASE_ORDER = "order.create-purchase-order";

    /* ---------- Messages ---------- */
    public static final String DETAIL_PO_NOT_FOUND = "Purchase order %s was not found";
    public static final String DETAIL_PO_CHANGED =
            "Purchase order %s changed since version %d; reload it and try again";
    public static final String DETAIL_PO_NOT_DRAFT = "Purchase order %s is %s; only a draft can be %s";
    public static final String DETAIL_PO_CANNOT_CANCEL = "Purchase order %s is %s; only a draft or sent order can be "
            + "cancelled";
    public static final String VERB_EDITED = "edited";
    public static final String VERB_SENT = "sent";
    public static final String DETAIL_SUPPLIER_UNAVAILABLE = "Supplier %s was not found or is inactive";
    public static final String DETAIL_PRODUCT_UNAVAILABLE = "Product %s was not found or is inactive";
    public static final String DETAIL_UNIT_UNAVAILABLE = "Unit %s was not found on product %s, or is inactive";
    public static final String DETAIL_DUPLICATE_LINE = "The product and unit %s appear on more than one line";
    public static final String DETAIL_AMOUNT_TOO_LARGE = "Line %d is too large: its quantity and cost overflow";

    /**
     * Not instantiable.
     */
    private PurchaseOrderConstants() {
    }
}
