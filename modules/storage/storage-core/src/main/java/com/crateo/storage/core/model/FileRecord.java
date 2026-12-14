package com.crateo.storage.core.model;

import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;
import static com.crateo.storage.core.constant.FileConstants.FIELD_COMMAND;
import static com.crateo.storage.core.constant.FileConstants.FIELD_FINGERPRINT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The record to write for a file already in S3.
 *
 * @param fileId      the new file's ID, the last part of its object key
 * @param contentType the type its check read from its bytes
 * @param fingerprint the command's fingerprint, with its content's SHA-256
 * @param command     the command that stored it
 */
public record FileRecord(
        @NotNull UUID fileId,
        @NotBlank String contentType,
        @NotNull @Valid StoreFileFingerprint fingerprint,
        @NotNull @Valid StoreFileCommand command
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null or
     *                         {@code contentType} is blank
     */
    public FileRecord {
        Guards.requireNonNull(fileId, FIELD_FILE_ID);
        Guards.requireNotBlank(contentType, FIELD_CONTENT_TYPE);
        Guards.requireNonNull(fingerprint, FIELD_FINGERPRINT);
        Guards.requireNonNull(command, FIELD_COMMAND);
    }
}
