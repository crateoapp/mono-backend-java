package com.crateo.storage.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT;
import static com.crateo.storage.api.StorageApiConstants.FIELD_STORED_BY;
import static com.crateo.storage.api.StorageApiConstants.MAX_FILE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.STORE_FILE_COMMAND_TO_STRING_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.storage.api.enums.FilePurpose;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Stores a file of business {@code businessId} for {@code purpose}. Its type is read from {@code content}, never taken
 * from the caller.
 *
 * @param idempotencyKey the command's key; a repeat returns the first result
 * @param businessId     the business that owns the file
 * @param purpose        what the file is for, which decides the types and sizes accepted
 * @param storedBy       the user storing it
 * @param content        the file's bytes
 */
public record StoreFileCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull UUID businessId,
        @NotNull FilePurpose purpose,
        @NotNull UUID storedBy,
        @NotNull @Size(min = MIN_FILE_BYTES, max = MAX_FILE_BYTES) byte[] content
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null, or {@code content} is
     *                         empty or larger than {@code MAX_FILE_BYTES}
     */
    public StoreFileCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
        Guards.requireNonNull(storedBy, FIELD_STORED_BY);
        Guards.requireNonNull(content, FIELD_CONTENT);
        Guards.requireBetween(content.length, MIN_FILE_BYTES, MAX_FILE_BYTES, FIELD_CONTENT);
    }

    /**
     * Compares every component, {@code content} by its bytes.
     *
     * @param other the object to compare with
     * @return whether {@code other} is an equal command
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return this == other || other instanceof StoreFileCommand(
                IdempotencyKey otherKey, UUID otherBusinessId, FilePurpose otherPurpose, UUID otherStoredBy,
                byte[] otherContent)
                && idempotencyKey.equals(otherKey) && businessId.equals(otherBusinessId) && purpose == otherPurpose
                && storedBy.equals(otherStoredBy) && Arrays.equals(content, otherContent);
    }

    /**
     * Hashes every component, {@code content} by its bytes.
     *
     * @return the hash
     */
    @Override
    public int hashCode() {
        return Objects.hash(idempotencyKey, businessId, purpose, storedBy, Arrays.hashCode(content));
    }

    /**
     * Describes the command with the content's size instead of its bytes.
     *
     * @return the description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(STORE_FILE_COMMAND_TO_STRING_FORMAT, idempotencyKey, businessId, purpose, storedBy,
                content.length);
    }
}
