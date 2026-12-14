package com.crateo.inventory.core.constant.product;

/**
 * Constants for products and their units: limits, the {@code product}, {@code product_unit} and
 * {@code product_price_change} tables and their columns, field names and messages.
 */
public final class ProductConstants {

    /* ---------- Limits ---------- */
    /** Longest SKU allowed, the size of {@code product.sku}. */
    public static final int MAX_SKU_LENGTH = 64;
    /** Longest product name allowed, the size of {@code product.name}. */
    public static final int MAX_PRODUCT_NAME_LENGTH = 150;
    /** Longest barcode allowed, the size of {@code product.barcode}. */
    public static final int MAX_BARCODE_LENGTH = 64;
    /** Longest unit name allowed, the size of {@code product_unit.name}. */
    public static final int MAX_UNIT_NAME_LENGTH = 30;
    /** Fewest and most pack units a product is created with, besides its base unit; also the most it keeps active. */
    public static final int MIN_PACK_UNITS = 0;
    public static final int MAX_PACK_UNITS = 10;
    /** Base units in the base unit itself. */
    public static final long BASE_UNIT_QTY = 1L;
    /** Fewest base units in a pack unit; one would repeat the base unit. */
    public static final long MIN_PACK_QTY = 2L;
    /** Lowest cost, price or reorder point. */
    public static final long MIN_AMOUNT = 0L;
    /** Digits of {@code DECIMAL(18,4)}, the type of costs. */
    public static final int COST_PRECISION = 18;
    /** Decimal places of {@code DECIMAL(18,4)}, the type of costs. */
    public static final int COST_SCALE = 4;

    /* ---------- Tables and columns ---------- */
    public static final String TABLE_PRODUCT = "product";
    public static final String TABLE_PRODUCT_UNIT = "product_unit";
    public static final String TABLE_PRODUCT_PRICE_CHANGE = "product_price_change";
    public static final String COLUMN_SKU = "sku";
    public static final String COLUMN_CATEGORY_ID = "category_id";
    public static final String COLUMN_BARCODE = "barcode";
    public static final String COLUMN_VAT_CLASS = "vat_class";
    public static final String COLUMN_AVG_COST = "avg_cost";
    public static final String COLUMN_REORDER_POINT = "reorder_point";
    public static final String COLUMN_PRODUCT_ID = "product_id";
    public static final String COLUMN_BASE_QTY = "base_qty";
    public static final String COLUMN_SELL_PRICE = "sell_price";
    public static final String COLUMN_UNIT_ID = "unit_id";
    public static final String COLUMN_OLD_PRICE = "old_price";
    public static final String COLUMN_NEW_PRICE = "new_price";
    /** The {@code ProductUnit} attribute pointing back to its product, the owner of the association. */
    public static final String ATTRIBUTE_PRODUCT = "product";
    /** {@code Product} attributes the product list filters on. */
    public static final String ATTRIBUTE_CATEGORY_ID = "categoryId";
    public static final String ATTRIBUTE_SKU = "sku";
    public static final String ATTRIBUTE_BARCODE = "barcode";
    /** Unique index refusing a second product with a SKU, ignoring case and accents. */
    public static final String UX_PRODUCT_BUSINESS_SKU = "ux_product_business_sku";
    /** Unique index refusing a second product with a barcode. */
    public static final String UX_PRODUCT_BUSINESS_BARCODE = "ux_product_business_barcode";
    /** Unique index refusing two units of a product with one name, ignoring case and accents. */
    public static final String UX_PRODUCT_UNIT_NAME = "ux_product_unit_name";
    /** Unique index refusing two units of a product holding the same number of base units. */
    public static final String UX_PRODUCT_UNIT_BASE_QTY = "ux_product_unit_base_qty";

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_PRODUCT_ID = "productId";
    public static final String FIELD_SKU = "sku";
    public static final String FIELD_BARCODE = "barcode";
    public static final String FIELD_VAT_CLASS = "vatClass";
    public static final String FIELD_REORDER_POINT = "reorderPoint";
    public static final String FIELD_COST_PRICE = "costPrice";
    public static final String FIELD_AVG_COST = "avgCost";
    public static final String FIELD_SELL_PRICE = "sellPrice";
    public static final String FIELD_BASE_QTY = "baseQty";
    public static final String FIELD_BASE_UNIT = "baseUnit";
    public static final String FIELD_PACK_UNITS = "packUnits";
    public static final String FIELD_DETAILS = "details";
    public static final String FIELD_PRODUCT = "product";
    public static final String FIELD_UNIT = "unit";
    public static final String FIELD_PRICE_CHANGE = "change";
    public static final String FIELD_QUERY = "query";
    public static final String FIELD_UNIT_ID = "unitId";

    /* ---------- Messages ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for a product the business does not have. */
    public static final String DETAIL_PRODUCT_NOT_FOUND = "Product %s was not found";
    /** Detail of the {@code COMMON_CONFLICT} error when the product changed since the version the caller saw. */
    public static final String DETAIL_PRODUCT_CHANGED = "Product %s changed since version %d; reload it and try again";
    /** Detail of the {@code COMMON_CONFLICT} error for a SKU another of the business's products has. */
    public static final String DETAIL_SKU_TAKEN = "A product with SKU %s already exists";
    /** Detail of the {@code COMMON_CONFLICT} error for a barcode another of the business's products has. */
    public static final String DETAIL_BARCODE_TAKEN = "A product with barcode %s already exists";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for two units of one product with the same name. */
    public static final String DETAIL_UNIT_NAME_REPEATED = "Each unit of a product needs its own name; %s is repeated";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for two pack units holding the same quantity. */
    public static final String DETAIL_PACK_QTY_REPEATED = "Each pack unit needs its own quantity; %d is repeated";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a base unit that does not hold exactly one. */
    public static final String DETAIL_BASE_UNIT_QTY = "The base unit holds exactly 1 base unit, not %d";
    /** Detail of the {@code COMMON_FORBIDDEN} error for a cost sent by a user who may not see costs. */
    public static final String DETAIL_COST_NOT_ALLOWED = "Setting a product's cost needs the COST_VIEW permission";
    /** Detail of the {@code COMMON_NOT_FOUND} error for a unit the product does not have. */
    public static final String DETAIL_UNIT_NOT_FOUND = "Product %s has no unit %s";
    /** Detail of the {@code COMMON_CONFLICT} error for a unit name another unit of the product has. */
    public static final String DETAIL_UNIT_NAME_TAKEN = "Product %s already has a unit named %s";
    /** Detail of the {@code COMMON_CONFLICT} error for a pack quantity another unit of the product holds. */
    public static final String DETAIL_PACK_QTY_TAKEN = "Product %s already has a unit of %d base units";
    /** Detail of the {@code COMMON_CONFLICT} error for deactivating a product's base unit. */
    public static final String DETAIL_BASE_UNIT_ALWAYS_ACTIVE = "The base unit of product %s can't be deactivated";
    /** Detail of the {@code COMMON_CONFLICT} error for a pack unit past {@code MAX_PACK_UNITS} active ones. */
    public static final String DETAIL_TOO_MANY_PACK_UNITS =
            "Product %s already has %d active pack units; deactivate one first";

    /**
     * Not instantiable.
     */
    private ProductConstants() {
    }
}
