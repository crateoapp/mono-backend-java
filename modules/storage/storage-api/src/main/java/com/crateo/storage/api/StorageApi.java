package com.crateo.storage.api;

import com.crateo.storage.api.dto.command.DeleteFileCommand;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.query.FileUrlQuery;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.api.dto.result.StoredFileResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * StorageModule's port for other modules: files kept in Amazon S3, owned by a business. Treat every call as remote:
 * today a local adapter answers it in this process, after a split an HTTP client does. The caller holds no
 * {@code TenantContext} scope, or the scope of the business it names, and calls outside its own transaction, since
 * these calls reach S3.
 */
public interface StorageApi {

    /**
     * Checks {@code command.content()} against its purpose and stores it. Idempotent: a repeat with the same
     * {@code idempotencyKey} and command returns the first result and stores nothing more.
     *
     * @param command the business, purpose, user and bytes
     * @return the new file's ID, type and size
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code STORAGE_FILE_TOO_LARGE},
     *                                                             {@code STORAGE_FILE_TYPE_NOT_ALLOWED} or
     *                                                             {@code STORAGE_FILE_INVALID} when the purpose
     *                                                             refuses the file; with
     *                                                             {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key
     *                                                             was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    StoredFileResult store(@NotNull @Valid StoreFileCommand command);

    /**
     * Returns the link to the file: a permanent public link for a public purpose such as {@code BUSINESS_LOGO}, or a
     * signed link valid for {@code crateo.storage.s3.presign-ttl}. Reads no database: a link to a file that was
     * deleted or never stored just answers {@code 404}.
     *
     * @param query the business, file and purpose
     * @return the link, and when a signed one expires
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    @NonNull
    FileUrlResult fileUrl(@NotNull @Valid FileUrlQuery query);

    /**
     * Deletes the file: marks it deleted, then removes it from S3. A file already deleted, unknown, or stored for
     * another purpose is left as it is.
     *
     * @param command the business, file and purpose
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for another business, or
     *                               the system scope
     */
    void delete(@NotNull @Valid DeleteFileCommand command);
}
