package com.crateo.platform.contracts.idempotency;

import java.util.regex.Pattern;

/**
 * Constants for {@code IdempotencyKey}: its length limit, allowed characters and field name.
 */
public final class IdempotencyKeyConstants {

    public static final int MAX_IDEMPOTENCY_KEY_LENGTH = 128;

    /**
     * Allowed idempotency key characters: letters, digits and {@code . _ : -}
     * (covers UUIDs and {@code locationId:productId}).
     */
    public static final String IDEMPOTENCY_KEY_REGEX = "[A-Za-z0-9._:-]+";

    /** Compiled {@code IDEMPOTENCY_KEY_REGEX}, for {@code Guards.requireMatches}. */
    public static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile(IDEMPOTENCY_KEY_REGEX);

    /* ---------- Field names used in validation messages ---------- */

    public static final String FIELD_IDEMPOTENCY_KEY = "idempotencyKey";

    /**
     * Prevents instantiation of this constants' holder.
     */
    private IdempotencyKeyConstants() {
    }
}
