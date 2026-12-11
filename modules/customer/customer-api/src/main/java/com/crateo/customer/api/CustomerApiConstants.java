package com.crateo.customer.api;

import java.util.regex.Pattern;

/**
 * Constants of CustomerModule's public contract.
 */
public final class CustomerApiConstants {

    /** Longest business name allowed, the size of {@code business.name}. */
    public static final int MAX_BUSINESS_NAME_LENGTH = 200;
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

    /* ---------- Field names used in validation messages ---------- */
    public static final String FIELD_IDEMPOTENCY_KEY = "idempotencyKey";
    public static final String FIELD_NAME = "name";
    public static final String FIELD_CREATED_BY = "createdBy";

    /**
     * Not instantiable.
     */
    private CustomerApiConstants() {
    }
}
