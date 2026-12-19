package com.crateo.customer.core.constant;

import java.util.regex.Pattern;

/**
 * Constants for suppliers, the businesses a distributor buys from: the {@code supplier} table and its columns, the
 * limits and formats of their details, field names and messages. The TIN column and length are
 * {@code BusinessConstants}'.
 */
public final class SupplierConstants {

    /* ---------- Table and columns ---------- */
    public static final String TABLE_SUPPLIER = "supplier";
    public static final String COLUMN_PHONE = "phone";
    public static final String COLUMN_EMAIL = "email";
    public static final String COLUMN_ADDRESS = "address";
    public static final String COLUMN_NOTES = "notes";

    /* ---------- Limits and formats ---------- */
    /** Longest supplier name allowed, the size of {@code supplier.name}. */
    public static final int MAX_SUPPLIER_NAME_LENGTH = 200;
    public static final int MAX_PHONE_LENGTH = 20;
    public static final int MAX_ADDRESS_LENGTH = 300;
    public static final int MAX_NOTES_LENGTH = 1000;
    /**
     * A phone number of 7–20 characters: an optional {@code +}, then digits, spaces, hyphens and brackets, ending
     * with a digit, e.g. {@code 0803 123 4567} or {@code +234 (803) 123-4567}.
     */
    public static final String PHONE_REGEX = "\\+?\\d[\\d ()-]{5,18}\\d";
    /** Compiled {@code PHONE_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern PHONE_PATTERN = Pattern.compile(PHONE_REGEX);

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_PHONE = "phone";
    public static final String FIELD_NOTES = "notes";
    public static final String FIELD_SUPPLIER_ID = "supplierId";
    public static final String FIELD_DETAILS = "details";

    /* ---------- Messages ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for a supplier the business does not have. */
    public static final String DETAIL_SUPPLIER_NOT_FOUND = "Supplier %s was not found";
    /** Detail of the {@code COMMON_CONFLICT} error when the supplier changed since the version the caller saw. */
    public static final String DETAIL_SUPPLIER_CHANGED =
            "Supplier %s changed since version %d; reload it and try again";
    /** Detail of the {@code COMMON_CONFLICT} error for a name another of the business's suppliers has. */
    public static final String DETAIL_SUPPLIER_NAME_TAKEN = "A supplier named %s already exists";

    /**
     * Not instantiable.
     */
    private SupplierConstants() {
    }
}
