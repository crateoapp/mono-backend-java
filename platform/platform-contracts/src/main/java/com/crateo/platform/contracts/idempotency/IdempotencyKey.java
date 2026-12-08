package com.crateo.platform.contracts.idempotency;

import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.IDEMPOTENCY_KEY_PATTERN;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.IDEMPOTENCY_KEY_REGEX;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.MAX_IDEMPOTENCY_KEY_LENGTH;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * The key every cross-module command carries; repeating a command with the same key returns the first
 * result. Up to {@code MAX_IDEMPOTENCY_KEY_LENGTH} characters of letters, digits and {@code . _ : -},
 * which covers UUIDs (e.g. {@code idempotencyKey = invoiceId}) and composite keys.
 *
 * @param value the key
 */
public record IdempotencyKey(
        @NotBlank @Size(max = MAX_IDEMPOTENCY_KEY_LENGTH)
        @Pattern(regexp = IDEMPOTENCY_KEY_REGEX)
        @NonNull String value
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is blank, too long,
     *                         or contains a character outside the allowed set
     */
    public IdempotencyKey {
        Guards.requireNotBlank(value, FIELD_IDEMPOTENCY_KEY);
        Guards.requireMaxLength(value, MAX_IDEMPOTENCY_KEY_LENGTH, FIELD_IDEMPOTENCY_KEY);
        Guards.requireMatches(value, IDEMPOTENCY_KEY_PATTERN, FIELD_IDEMPOTENCY_KEY);
    }

    /**
     * Creates a key from a string, e.g. an {@code Idempotency-Key} request header.
     *
     * @param value the key
     * @return the {@code IdempotencyKey}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code value} is invalid
     */
    public static @NonNull IdempotencyKey of(
            @NotBlank @Size(max = MAX_IDEMPOTENCY_KEY_LENGTH)
            @Pattern(regexp = IDEMPOTENCY_KEY_REGEX)
            @NonNull String value
    ) {
        return new IdempotencyKey(value);
    }

    /**
     * Creates a key from an ID, e.g. {@code IdempotencyKey.of(invoiceId)}.
     *
     * @param id the ID to use as the key
     * @return the {@code IdempotencyKey}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code id} is null
     */
    public static @NonNull IdempotencyKey of(@NotNull @NonNull UUID id) {
        Guards.requireNonNull(id, FIELD_IDEMPOTENCY_KEY);
        return new IdempotencyKey(id.toString());
    }

    /**
     * Returns the bare key.
     *
     * @return {@code value}
     */
    @Override
    public @NonNull String toString() {
        return value;
    }
}
