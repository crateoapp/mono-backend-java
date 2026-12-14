package com.crateo.storage.api.dto.result;

import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;
import static com.crateo.storage.api.StorageApiConstants.FIELD_SIZE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * A file just stored.
 *
 * @param fileId      the file's ID, which the caller keeps to link or delete it
 * @param contentType the type read from its bytes, e.g. {@code image/png}
 * @param sizeBytes   its size
 */
public record StoredFileResult(
        @NotNull UUID fileId,
        @NotBlank String contentType,
        @Min(MIN_FILE_BYTES) long sizeBytes
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code fileId} is null,
     *                         {@code contentType} is blank or {@code sizeBytes} is below {@code MIN_FILE_BYTES}
     */
    public StoredFileResult {
        Guards.requireNonNull(fileId, FIELD_FILE_ID);
        Guards.requireNotBlank(contentType, FIELD_CONTENT_TYPE);
        Guards.requireAtLeast(sizeBytes, MIN_FILE_BYTES, FIELD_SIZE_BYTES);
    }
}
