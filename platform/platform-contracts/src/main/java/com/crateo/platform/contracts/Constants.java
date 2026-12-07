package com.crateo.platform.contracts;

import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Constants shared by the framework-free contract types in {@code platform-contracts}.
 * Each module keeps its own {@code Constants} class; this one holds only what the contracts need.
 */
public final class Constants {

    /* ---------- Money ---------- */

    /** Rounding applied whenever a {@code Money} amount is scaled; banker's rounding per the VAT rule. */
    public static final RoundingMode MONEY_ROUNDING = RoundingMode.HALF_EVEN;

    /** Scale of a minor-unit amount (whole kobo). */
    public static final int MINOR_UNIT_SCALE = 0;

    /** Shape of an ISO 4217 code for {@code @Pattern}; {@code Money} also checks the code is a known currency. */
    public static final String CURRENCY_CODE_REGEX = "[A-Z]{3}";

    /* ---------- Error codes ---------- */

    /** Module prefix of the platform-wide error codes. */
    public static final String COMMON_MODULE = "COMMON";

    /** Separator between the module prefix and the error name, e.g. {@code INVENTORY_INSUFFICIENT_STOCK}. */
    public static final String ERROR_CODE_SEPARATOR = "_";

    public static final int HTTP_BAD_REQUEST = 400;
    public static final int HTTP_UNAUTHORIZED = 401;
    public static final int HTTP_FORBIDDEN = 403;
    public static final int HTTP_NOT_FOUND = 404;
    public static final int HTTP_METHOD_NOT_ALLOWED = 405;
    public static final int HTTP_NOT_ACCEPTABLE = 406;
    public static final int HTTP_CONFLICT = 409;
    public static final int HTTP_UNSUPPORTED_MEDIA_TYPE = 415;
    public static final int HTTP_UNPROCESSABLE_CONTENT = 422;
    public static final int HTTP_TOO_MANY_REQUESTS = 429;
    public static final int HTTP_INTERNAL_SERVER_ERROR = 500;
    public static final int HTTP_SERVICE_UNAVAILABLE = 503;

    /* ---------- Events and topics ---------- */

    /** Topic name template: {@code crateo.<module>.<event>.v<n>}. */
    public static final String TOPIC_FORMAT = "crateo.%s.%s.v%d";

    /**
     * Lower-case kebab-case, used for the module and event parts of a topic name. Possessive quantifiers
     * ({@code *+}, {@code ++}) stop backtracking, so long inputs cannot overflow the stack; they match the
     * same strings because {@code [a-z0-9]} never matches {@code -}. A string so {@code @Pattern} can use it.
     */
    public static final String KEBAB_CASE_REGEX = "[a-z][a-z0-9]*+(?:-[a-z0-9]++)*+";

    /** Compiled {@code KEBAB_CASE_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern KEBAB_CASE = Pattern.compile(KEBAB_CASE_REGEX);

    /** Lowest valid event schema version. */
    public static final int MIN_EVENT_VERSION = 1;

    /** Lowest valid aggregate version (JPA {@code @Version} starts at zero). */
    public static final long MIN_AGGREGATE_VERSION = 0L;

    /* ---------- Pagination ---------- */

    public static final int MIN_PAGE_SIZE = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_CURSOR_LENGTH = 512;

    /* ---------- Idempotency ---------- */

    public static final int MAX_IDEMPOTENCY_KEY_LENGTH = 128;

    /** Allowed idempotency key characters: letters, digits and {@code . _ : -} (covers UUIDs and {@code locationId:productId}). */
    public static final String IDEMPOTENCY_KEY_REGEX = "[A-Za-z0-9._:-]+";

    /** Compiled {@code IDEMPOTENCY_KEY_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile(IDEMPOTENCY_KEY_REGEX);

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_CURRENCY = "currency";
    public static final String FIELD_OTHER = "other";
    public static final String FIELD_FACTOR = "factor";
    public static final String FIELD_VALUE = "value";
    public static final String FIELD_ERROR_CODE = "errorCode";
    public static final String FIELD_MODULE = "module";
    public static final String FIELD_EVENT = "event";
    public static final String FIELD_EVENT_ID = "eventId";
    public static final String FIELD_EVENT_TYPE = "eventType";
    public static final String FIELD_EVENT_VERSION = "eventVersion";
    public static final String FIELD_OCCURRED_AT = "occurredAt";
    public static final String FIELD_BUSINESS_ID = "businessId";
    public static final String FIELD_AGGREGATE_TYPE = "aggregateType";
    public static final String FIELD_AGGREGATE_ID = "aggregateId";
    public static final String FIELD_AGGREGATE_VERSION = "aggregateVersion";
    public static final String FIELD_PAYLOAD = "payload";
    public static final String FIELD_CURSOR = "cursor";
    public static final String FIELD_SIZE = "size";
    public static final String FIELD_ITEMS = "items";
    public static final String FIELD_IDEMPOTENCY_KEY = "idempotencyKey";

    /* ---------- Message templates (String.format) ---------- */

    public static final String MSG_REQUIRED = "%s must not be null";
    public static final String MSG_BLANK = "%s must not be blank";
    public static final String MSG_AT_LEAST = "%s must be at least %d but was %d";
    public static final String MSG_BETWEEN = "%s must be between %d and %d but was %d";
    public static final String MSG_MAX_LENGTH = "%s must be at most %d characters but was %d";
    public static final String MSG_INVALID_FORMAT = "%s has an invalid format";
    public static final String MSG_UNKNOWN_CURRENCY = "%s is not an ISO 4217 currency code";
    public static final String MSG_CURRENCY_MISMATCH = "Cannot combine amounts in %s and %s";
    public static final String MSG_INVALID_UUID = "%s is not a valid UUID";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private Constants() {
    }
}
