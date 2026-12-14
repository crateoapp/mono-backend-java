package com.crateo.customer.core.constant;

import java.util.Currency;
import java.util.Locale;
import java.util.Set;

/**
 * Constants for businesses, the tenants: defaults, the {@code business} table and its columns, the settings' limits
 * and formats, messages, and the idempotent operation that creates one.
 */
public final class BusinessConstants {

    /** Every business starts in naira (PRD M1). */
    public static final Currency DEFAULT_CURRENCY = Currency.getInstance("NGN");
    /** Length of an ISO 4217 code, the size of {@code business.currency}. */
    public static final int CURRENCY_CODE_LENGTH = 3;

    /** Prefix of a new business's invoices until the owner sets another. */
    public static final String DEFAULT_INVOICE_PREFIX = "INV";

    /* ---------- Table and columns ---------- */
    public static final String TABLE_BUSINESS = "business";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_CURRENCY = "currency";
    public static final String COLUMN_LEGAL_NAME = "legal_name";
    public static final String COLUMN_TIN = "tin";
    public static final String COLUMN_VAT_REGISTERED = "vat_registered";
    public static final String COLUMN_INVOICE_PREFIX = "invoice_prefix";
    public static final String COLUMN_ADDRESS_LINE1 = "address_line1";
    public static final String COLUMN_ADDRESS_LINE2 = "address_line2";
    public static final String COLUMN_CITY = "city";
    public static final String COLUMN_REGION = "region";
    public static final String COLUMN_POSTAL_CODE = "postal_code";
    public static final String COLUMN_COUNTRY_CODE = "country_code";
    public static final String COLUMN_UPDATED_BY = "updated_by";
    public static final String COLUMN_LOGO_FILE_ID = "logo_file_id";

    /* ---------- Profile limits ---------- */
    public static final int MAX_LEGAL_NAME_LENGTH = 200;
    public static final int MAX_TIN_LENGTH = 20;
    public static final int MAX_INVOICE_PREFIX_LENGTH = 10;
    public static final int MAX_ADDRESS_LINE_LENGTH = 200;
    public static final int MAX_CITY_LENGTH = 100;
    public static final int MAX_REGION_LENGTH = 100;
    public static final int MAX_POSTAL_CODE_LENGTH = 20;
    /** Length of an ISO 3166-1 alpha-2 code, the size of {@code business.country_code}. */
    public static final int COUNTRY_CODE_LENGTH = 2;
    /**
     * A tax ID of 5–20 characters from any country: letters, digits, spaces, dots, slashes and hyphens, starting and
     * ending with a letter or digit, e.g. {@code 12345678-0001}, {@code P0012345678} or {@code GB 123 4567 89}.
     */
    public static final String TIN_REGEX = "[A-Za-z0-9][A-Za-z0-9 ./-]{3,18}[A-Za-z0-9]";
    /**
     * 1–10 capital letters, digits and hyphens, starting with a letter or digit, e.g. {@code INV} or {@code OKD-24}.
     */
    public static final String INVOICE_PREFIX_REGEX = "[A-Z0-9][A-Z0-9-]{0,9}";
    /** Two capital letters; whether the code is a real country is checked against {@code ISO_COUNTRY_CODES}. */
    public static final String COUNTRY_CODE_REGEX = "[A-Z]{2}";
    /** Every ISO 3166-1 alpha-2 code the JDK knows. */
    public static final Set<String> ISO_COUNTRY_CODES = Set.of(Locale.getISOCountries());

    /* ---------- Field names ---------- */
    public static final String FIELD_VERSION = "version";
    public static final String FIELD_UPDATED_BY = "updatedBy";
    public static final String FIELD_SETTINGS = "settings";

    /* ---------- Messages ---------- */
    /** Detail of the {@code COMMON_NOT_FOUND} error for an unknown business ID. */
    public static final String DETAIL_BUSINESS_NOT_FOUND = "Business %s was not found";
    /** Detail of the {@code COMMON_CONFLICT} error when the settings changed since the version the caller saw. */
    public static final String DETAIL_BUSINESS_CHANGED =
            "Business %s settings changed since version %d; reload them and try again";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a VAT-registered business without a TIN. */
    public static final String MSG_TIN_REQUIRED_WHEN_VAT_REGISTERED = "tin is required when vatRegistered is true";
    /** Detail of the {@code COMMON_VALIDATION_FAILED} error for a country code no country has. */
    public static final String MSG_UNKNOWN_COUNTRY = "countryCode %s is not an ISO 3166-1 alpha-2 country code";

    /* ---------- Idempotent operations ---------- */
    /** {@code CommandIdempotency} operation of {@code BusinessService.create}. */
    public static final String OPERATION_CREATE_BUSINESS = "customer.create-business";

    /**
     * Not instantiable.
     */
    private BusinessConstants() {
    }
}
