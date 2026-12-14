package com.crateo.storage.core.service;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.model.FileRecord;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * The database side of stored files, each method one short {@code @StorageTransactional} transaction, so
 * {@code StoredFileService} keeps its S3 calls outside them.
 */
@Validated
public interface StoredFileRecordService {

    /**
     * Writes the {@code stored_file} row once per {@code idempotencyKey}: a repeat with the same fingerprint returns
     * the first result and writes nothing.
     *
     * @param fileRecord the file, its type and fingerprint, and the command
     * @return the stored file, or the first result on a repeat
     * @throws ConstraintViolationException when {@code fileRecord} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was used for a
     *                                      different command
     */
    StoredFileResult save(@NotNull @Valid FileRecord fileRecord);

    /**
     * Marks file {@code fileId} of business {@code businessId}, stored for {@code purpose}, deleted, with one
     * conditional update.
     *
     * @param businessId the business
     * @param fileId     the file
     * @param purpose    the purpose it was stored for
     * @return whether it was marked now; {@code false} when it was already deleted, is unknown, or has another purpose
     * @throws ConstraintViolationException when an argument is null
     */
    boolean markDeleted(@NotNull UUID businessId, @NotNull UUID fileId, @NotNull FilePurpose purpose);
}
