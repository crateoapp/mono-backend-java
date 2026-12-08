package com.crateo.platform.core.idempotency;

import static com.crateo.platform.core.idempotency.IdempotencyConstants.STORED_RECORD_FORMAT;

import jakarta.validation.constraints.NotNull;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * What an existing {@code idempotency_record} row holds. Built only by {@code IdempotencyRecordRepository} from a row,
 * so its constraints are documentation. {@code equals}, {@code hashCode} and {@code toString} use the hash's bytes,
 * not the array's identity.
 *
 * @param requestHash the first request's hash
 * @param response    the first result as JSON, or {@code null} if it was never stored
 */
record StoredRecord(@NotNull byte[] requestHash, @Nullable String response) {

    /**
     * Returns whether {@code other} is a {@code StoredRecord} with the same hash bytes and response.
     *
     * @param other the object to compare with
     * @return {@code true} when equal
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof StoredRecord(byte[] otherHash, var otherResponse)
                && Arrays.equals(requestHash, otherHash)
                && Objects.equals(response, otherResponse);
    }

    /**
     * Returns a hash code from the hash bytes and the response.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(requestHash), response);
    }

    /**
     * Returns the record with the hash as hex.
     *
     * @return the text form
     */
    @Override
    public String toString() {
        return String.format(STORED_RECORD_FORMAT, HexFormat.of().formatHex(requestHash), response);
    }
}
