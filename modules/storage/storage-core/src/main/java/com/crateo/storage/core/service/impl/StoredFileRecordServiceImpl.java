package com.crateo.storage.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.storage.core.constant.FileConstants.OPERATION_STORE_FILE;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_COMMAND_IDEMPOTENCY;

import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.config.StorageTransactional;
import com.crateo.storage.core.entity.StoredFile;
import com.crateo.storage.core.model.FileRecord;
import com.crateo.storage.core.repo.StoredFileRepo;
import com.crateo.storage.core.service.StoredFileRecordService;
import java.time.Clock;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * The {@code StoredFileRecordService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class StoredFileRecordServiceImpl implements StoredFileRecordService {

    private final Clock clock;
    private final StoredFileRepo storedFileRepo;
    private final CommandIdempotency commandIdempotency;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each record
     * @param storedFileRepo     the stored-file rows
     * @param commandIdempotency the storage module's command idempotency
     */
    public StoredFileRecordServiceImpl(
            Clock clock,
            StoredFileRepo storedFileRepo,
            @Qualifier(STORAGE_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency
    ) {
        this.clock = clock;
        this.storedFileRepo = storedFileRepo;
        this.commandIdempotency = commandIdempotency;
    }

    @Override
    @StorageTransactional
    public StoredFileResult save(FileRecord fileRecord) {
        StoreFileCommand command = fileRecord.command();
        return commandIdempotency.call(OPERATION_STORE_FILE, command.idempotencyKey(), fileRecord.fingerprint(),
                StoredFileResult.class, () -> {
                    long sizeBytes = command.content().length;
                    byte[] sha256 = HexFormat.of().parseHex(fileRecord.fingerprint().sha256Hex());
                    storedFileRepo.save(new StoredFile(fileRecord.fileId(), clock.instant(), command.storedBy(),
                            command.businessId(), command.purpose(), fileRecord.contentType(), sizeBytes, sha256));
                    return new StoredFileResult(fileRecord.fileId(), fileRecord.contentType(), sizeBytes);
                });
    }

    @Override
    @StorageTransactional
    public boolean markDeleted(UUID businessId, UUID fileId, FilePurpose purpose) {
        return storedFileRepo.markDeleted(fileId, clock.instant(), purpose.name(), businessId) != NO_ROWS_CHANGED;
    }
}
