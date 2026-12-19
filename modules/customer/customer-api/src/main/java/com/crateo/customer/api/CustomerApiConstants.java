package com.crateo.customer.api;

import com.crateo.platform.contracts.event.Topics;
import java.util.regex.Pattern;

/**
 * Constants of CustomerModule's public contract: its module name, business names and the events it publishes.
 */
public final class CustomerApiConstants {

    /** The module's name: its persistence wiring, route prefix and topic names all use it. */
    public static final String CUSTOMER_MODULE = "customer";

    /**
     * A business name of at least two words separated by spaces, e.g. {@code Okafor Distribution} or
     * {@code Bisi & Sons}, not {@code Okafor}. A word is any run of non-whitespace characters; the space ({@code ' '})
     * is the only separator, so tabs and line breaks are refused anywhere. Leading and trailing spaces are allowed
     * (the name is stored trimmed). Possessive quantifiers ({@code *+}, {@code ++}) stop backtracking, so a long
     * input can't stall the match. A string so {@code @Pattern} can use it.
     */
    public static final String BUSINESS_NAME_REGEX = " *+\\S++(?: ++\\S++)++ *+";
    /** Compiled {@code BUSINESS_NAME_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern BUSINESS_NAME_PATTERN = Pattern.compile(BUSINESS_NAME_REGEX);

    /* ---------- Business profile field names ---------- */
    public static final String FIELD_LEGAL_NAME = "legalName";
    public static final String FIELD_TIN = "tin";
    public static final String FIELD_INVOICE_PREFIX = "invoicePrefix";
    public static final String FIELD_ADDRESS = "address";
    public static final String FIELD_LINE1 = "line1";
    public static final String FIELD_CITY = "city";
    public static final String FIELD_COUNTRY_CODE = "countryCode";

    /* ---------- Supplier lookup ---------- */
    public static final String FIELD_ID = "id";
    /** Fewest supplier IDs one {@code findSuppliers} call may ask about. */
    public static final int MIN_SUPPLIER_IDS = 1;
    /** Most supplier IDs one {@code findSuppliers} call may ask about; it looks IDs up rather than listing. */
    public static final int MAX_SUPPLIER_IDS = 100;
    public static final String FIELD_SUPPLIER_IDS = "supplierIds";
    public static final String FIELD_SUPPLIERS = "suppliers";

    /* ---------- Events ---------- */
    /** Aggregate type of every business event; the business ID is the aggregate ID and the Kafka key. */
    public static final String AGGREGATE_BUSINESS = "Business";
    public static final String EVENT_BUSINESS_PROFILE_CHANGED = "BusinessProfileChanged";
    public static final int BUSINESS_PROFILE_CHANGED_VERSION = 1;
    /** {@code crateo.customer.business-profile-changed.v1}. */
    public static final String TOPIC_BUSINESS_PROFILE_CHANGED =
            Topics.name(CUSTOMER_MODULE, "business-profile-changed", BUSINESS_PROFILE_CHANGED_VERSION);
    public static final String EVENT_BUSINESS_LOGO_CHANGED = "BusinessLogoChanged";
    public static final int BUSINESS_LOGO_CHANGED_VERSION = 1;
    /** {@code crateo.customer.business-logo-changed.v1}. */
    public static final String TOPIC_BUSINESS_LOGO_CHANGED =
            Topics.name(CUSTOMER_MODULE, "business-logo-changed", BUSINESS_LOGO_CHANGED_VERSION);

    /**
     * Not instantiable.
     */
    private CustomerApiConstants() {
    }
}
