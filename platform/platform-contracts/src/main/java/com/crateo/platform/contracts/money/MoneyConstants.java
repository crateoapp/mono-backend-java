package com.crateo.platform.contracts.money;

import java.math.RoundingMode;
import java.util.Currency;

/**
 * Constants for {@code Money}: the default currency, rounding, scale, the currency code shape, and the money
 * validation messages.
 */
public final class MoneyConstants {

    /** Every business starts in naira, and the MVP prices everything in it (PRD M1). */
    public static final Currency DEFAULT_CURRENCY = Currency.getInstance("NGN");
    /** Length of an ISO 4217 code, the size of every {@code currency} column. */
    public static final int CURRENCY_CODE_LENGTH = 3;

    /** Rounding applied whenever a {@code Money} amount is scaled; banker's rounding per the VAT rule. */
    public static final RoundingMode MONEY_ROUNDING = RoundingMode.HALF_EVEN;

    /** Scale of a minor-unit amount (whole kobo). */
    public static final int MINOR_UNIT_SCALE = 0;

    /** Shape of an ISO 4217 code for {@code @Pattern}; {@code Money} also checks the code is a known currency. */
    public static final String CURRENCY_CODE_REGEX = "[A-Z]{3}";

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_CURRENCY = "currency";
    public static final String FIELD_OTHER = "other";
    public static final String FIELD_FACTOR = "factor";

    /* ---------- Message templates (String.format) ---------- */

    public static final String MSG_UNKNOWN_CURRENCY = "%s is not an ISO 4217 currency code";
    public static final String MSG_CURRENCY_MISMATCH = "Cannot combine amounts in %s and %s";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private MoneyConstants() {
    }
}
