package com.crateo.platform.contracts;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Validation messages, field names, the system tenant ID, the hash algorithm and the email address shape shared across
 * the contract types in {@code platform-contracts}, the platform and the modules. A constant used in more than one
 * module or platform library lives here or in the lowest platform layer all its users depend on, never as a copy.
 * Feature-specific constants live next to their feature: {@code MoneyConstants}, {@code ErrorConstants},
 * {@code EventConstants}, {@code PageConstants} and {@code IdempotencyKeyConstants}.
 */
public final class Constants {

    /* ---------- Email addresses ---------- */

    /** Longest email address allowed (RFC 5321 path limit). */
    public static final int MAX_EMAIL_LENGTH = 254;
    /**
     * A pragmatic email shape: one {@code @}, no spaces, and a domain with at least one dot. Full RFC 5322 is not
     * attempted; the address is proven by the verification email. Possessive quantifiers ({@code ++}) stop
     * backtracking, so long inputs cannot overflow the stack; they match the same strings because no part can match
     * the character that ends it. A string so {@code @Pattern} can use it.
     */
    public static final String EMAIL_REGEX = "[^@\\s]++@[^@\\s.]++(?:\\.[^@\\s.]++)++";
    /** Compiled {@code EMAIL_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern EMAIL_PATTERN = Pattern.compile(EMAIL_REGEX);

    /* ---------- Businesses ---------- */

    /**
     * Longest business name allowed, the size of CustomerModule's {@code business.name}. Here, not in
     * {@code customer-api}, because modules that may not call CustomerModule (VerificationModule's invite email) carry
     * the name too.
     */
    public static final int MAX_BUSINESS_NAME_LENGTH = 200;

    /* ---------- Tenancy ---------- */

    /**
     * The ID of the system (root) tenant: what a system scope stands for wherever a tenant is needed, e.g. the tenant
     * identifier Hibernate sees, so no tenant filter applies, and the {@code business_id} of a system-scoped
     * idempotency record. Never a real business ID (UUIDv7 IDs are never all zeros).
     */
    public static final UUID SYSTEM_TENANT_ID = new UUID(0L, 0L);

    /* ---------- Hashing ---------- */

    /** {@code MessageDigest} algorithm for request hashes, token hashes and rate-limit keys. */
    public static final String SHA_256 = "SHA-256";
    /** Length of a SHA-256 digest, the size of every {@code BINARY(32)} token-hash column. */
    public static final int SHA_256_BYTES = 32;

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_BUSINESS_ID = "businessId";
    public static final String FIELD_USER_ID = "userId";
    public static final String FIELD_LOCATION_ID = "locationId";
    public static final String FIELD_LOCATION_IDS = "locationIds";
    public static final String FIELD_CREATED_BY = "createdBy";
    public static final String FIELD_NAME = "name";
    public static final String FIELD_MODULE = "module";
    public static final String FIELD_EMAIL = "email";
    public static final String FIELD_FIRST_NAME = "firstName";
    public static final String FIELD_LAST_NAME = "lastName";
    public static final String FIELD_BUSINESS_NAME = "businessName";
    public static final String FIELD_TOKEN_HASH = "tokenHash";
    public static final String FIELD_EXPIRES_AT = "expiresAt";
    public static final String FIELD_PURPOSE = "purpose";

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
