package com.crateo.storage.core.service;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.dto.command.DeleteFileCommand;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.query.FileUrlQuery;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.api.dto.result.StoredFileResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Stores, links and deletes files. Calls S3 outside any transaction; the caller runs in the owning business's
 * {@code TenantContext} scope.
 */
@Validated
public interface StoredFileService {

    /**
     * Checks the content against its purpose, uploads it as {@code <visibility prefix>/<businessId>/<new fileId>},
     * then records it. If the record fails, or the command is a repeat whose first result is kept, the object just
     * uploaded is deleted.
     *
     * @param command the business, purpose, user and bytes
     * @return the stored file, or the first result on a repeat
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code STORAGE_FILE_TOO_LARGE}, {@code STORAGE_FILE_TYPE_NOT_ALLOWED}
     *                                      or {@code STORAGE_FILE_INVALID} when the purpose refuses the file; with
     *                                      {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for a
     *                                      different command
     */
    StoredFileResult store(@NotNull @Valid StoreFileCommand command);

    /**
     * Returns the file's link without reading the database: permanent for a public purpose, signed for a private one.
     *
     * @param query the business, file and purpose
     * @return the link, and when a signed one expires
     * @throws ConstraintViolationException when {@code query} is null or invalid
     */
    FileUrlResult fileUrl(@NotNull @Valid FileUrlQuery query);

    /**
     * Marks the file deleted, then deletes its object from S3, also when it was already marked, so a retry finishes
     * a delete whose S3 call failed.
     *
     * @param command the business, file and purpose
     * @throws ConstraintViolationException when {@code command} is null or invalid
     */
    void delete(@NotNull @Valid DeleteFileCommand command);
}
