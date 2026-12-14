package com.crateo.storage.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.storage.api.enums.FilePurpose;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Deletes file {@code fileId} of business {@code businessId}, stored for {@code purpose}.
 *
 * @param idempotencyKey the command's key; deleting is idempotent by nature, so a repeat changes nothing
 * @param businessId     the business that owns the file
 * @param fileId         the file
 * @param purpose        the purpose it was stored for; a file stored for another purpose is left as it is
 */
public record DeleteFileCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull UUID businessId,
        @NotNull UUID fileId,
        @NotNull FilePurpose purpose
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null
     */
    public DeleteFileCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(fileId, FIELD_FILE_ID);
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
    }
}
