package com.crateo.platform.contracts;

/**
 * Validation messages and field names shared across the contract types in {@code platform-contracts}.
 * Feature-specific constants live next to their feature: {@code MoneyConstants}, {@code ErrorConstants},
 * {@code EventConstants}, {@code PageConstants} and {@code IdempotencyKeyConstants}.
 */
public final class Constants {

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_VALUE = "value";
    public static final String FIELD_BUSINESS_ID = "businessId";

    /* ---------- Message templates (String.format) ---------- */

    public static final String MSG_REQUIRED = "%s must not be null";
    public static final String MSG_BLANK = "%s must not be blank";
    public static final String MSG_AT_LEAST = "%s must be at least %d but was %d";
    public static final String MSG_BETWEEN = "%s must be between %d and %d but was %d";
    public static final String MSG_MAX_LENGTH = "%s must be at most %d characters but was %d";
    public static final String MSG_INVALID_FORMAT = "%s has an invalid format";
    public static final String MSG_INVALID_UUID = "%s is not a valid UUID";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private Constants() {
    }
}
