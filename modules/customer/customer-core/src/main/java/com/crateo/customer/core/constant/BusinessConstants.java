package com.crateo.customer.core.constant;

import java.util.Currency;

/**
 * Constants for businesses, the tenants: the default currency, the {@code business} table and its columns, and the
 * idempotent operation that creates one.
 */
public final class BusinessConstants {

    /** Every business starts in naira (PRD M1). */
    public static final Currency DEFAULT_CURRENCY = Currency.getInstance("NGN");
    /** Length of an ISO 4217 code, the size of {@code business.currency}. */
    public static final int CURRENCY_CODE_LENGTH = 3;

    /* ---------- Table and columns ---------- */
    public static final String TABLE_BUSINESS = "business";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_CURRENCY = "currency";

    /* ---------- Messages ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for an unknown business ID. */
    public static final String DETAIL_BUSINESS_NOT_FOUND = "Business %s was not found";

    /* ---------- Idempotent operations ---------- */
    /** {@code CommandIdempotency} operation of {@code BusinessService.create}. */
    public static final String OPERATION_CREATE_BUSINESS = "customer.create-business";

    /**
     * Not instantiable.
     */
    private BusinessConstants() {
    }
}
