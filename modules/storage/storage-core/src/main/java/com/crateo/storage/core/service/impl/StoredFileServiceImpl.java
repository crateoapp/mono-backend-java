package com.crateo.storage.core.service.impl;

import static com.crateo.storage.core.constant.FileConstants.MSG_FILE_CHECKS_MISMATCH;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.api.dto.command.DeleteFileCommand;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.query.FileUrlQuery;
import com.crateo.storage.api.dto.result.FileUrlResult;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.component.FileCheck;
import com.crateo.storage.core.component.ObjectStore;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import com.crateo.storage.core.model.FileRecord;
import com.crateo.storage.core.model.StoreFileFingerprint;
import com.crateo.storage.core.service.StoredFileRecordService;
import com.crateo.storage.core.service.StoredFileService;
import com.crateo.storage.core.util.ObjectKeys;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code StoredFileService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class StoredFileServiceImpl implements StoredFileService {

    private static final Logger log = LoggerFactory.getLogger(StoredFileServiceImpl.class);

    private final ObjectStore objectStore;
    private final StoredFileRecordService storedFileRecordService;
    private final Map<FilePurpose, FileCheck> fileChecks;

    /**
     * Creates the service, with exactly one {@code FileCheck} per {@code FilePurpose}.
     *
     * @param objectStore             the S3 bucket
     * @param storedFileRecordService writes the records
     * @param fileChecks              one check per purpose
     * @throws IllegalStateException when a purpose has no check, or more than one
     */
    public StoredFileServiceImpl(
            ObjectStore objectStore,
            StoredFileRecordService storedFileRecordService,
            List<FileCheck> fileChecks
    ) {
        this.objectStore = objectStore;
        this.storedFileRecordService = storedFileRecordService;
        this.fileChecks = byPurpose(fileChecks);
    }

    @Override
    public StoredFileResult store(StoreFileCommand command) {
        CheckedFile checked = fileChecks.get(command.purpose()).check(command.content());
        StoreFileFingerprint fingerprint = StoreFileFingerprint.of(command, Sha256.digest(command.content()));
        UUID fileId = Ids.newId();
        String key = ObjectKeys.of(checked.visibility(), command.businessId(), fileId);
        objectStore.put(key, checked, command.content());
        StoredFileResult result = saveOrDelete(key, new FileRecord(fileId, checked.contentType(), fingerprint,
                command));
        if (!result.fileId().equals(fileId)) {
            deleteLeftover(key);
            return result;
        }
        log.info("Stored file {} ({}, {} bytes) for business {} by user {}", fileId, command.purpose(),
                result.sizeBytes(), command.businessId(), command.storedBy());
        return result;
    }

    @Override
    public FileUrlResult fileUrl(FileUrlQuery query) {
        FileVisibility visibility = fileChecks.get(query.purpose()).visibility();
        String key = ObjectKeys.of(visibility, query.businessId(), query.fileId());
        return switch (visibility) {
            case PUBLIC -> objectStore.publicUrl(key);
            case PRIVATE -> objectStore.presignGet(key);
        };
    }

    @Override
    public void delete(DeleteFileCommand command) {
        FileVisibility visibility = fileChecks.get(command.purpose()).visibility();
        boolean marked = storedFileRecordService.markDeleted(command.businessId(), command.fileId(),
                command.purpose());
        objectStore.delete(ObjectKeys.of(visibility, command.businessId(), command.fileId()));
        if (marked) {
            log.info("Deleted file {} of business {}", command.fileId(), command.businessId());
        }
    }

    /**
     * Saves the row of the file whose object is already under {@code key}; if that fails, deletes the object before
     * rethrowing, so no unsaved object stays behind.
     *
     * @param key        the object key
     * @param fileRecord the row to save
     * @return the stored file, or the first result on a repeat
     */
    private StoredFileResult saveOrDelete(String key, FileRecord fileRecord) {
        try {
            return storedFileRecordService.save(fileRecord);
        } catch (RuntimeException e) {
            deleteLeftover(key);
            throw e;
        }
    }

    /**
     * Deletes an object that no record points to. A failure is logged, not thrown: the caller's own outcome stands,
     * and the object is only an orphan in the bucket.
     *
     * @param key the object key
     */
    private void deleteLeftover(String key) {
        try {
            objectStore.delete(key);
        } catch (RuntimeException e) {
            log.warn("Could not delete unrecorded object {}; it stays in the bucket as an orphan", key, e);
        }
    }

    /**
     * Indexes {@code fileChecks} by purpose, refusing a missing or doubled purpose so a wiring mistake stops startup.
     *
     * @param fileChecks the checks
     * @return each purpose's check
     * @throws IllegalStateException when a purpose has no check, or more than one
     */
    private static Map<FilePurpose, FileCheck> byPurpose(List<FileCheck> fileChecks) {
        Map<FilePurpose, FileCheck> byPurpose = new EnumMap<>(FilePurpose.class);
        fileChecks.forEach(fileCheck -> byPurpose.put(fileCheck.purpose(), fileCheck));
        if (byPurpose.size() != fileChecks.size() || !byPurpose.keySet().equals(EnumSet.allOf(FilePurpose.class))) {
            throw new IllegalStateException(String.format(MSG_FILE_CHECKS_MISMATCH,
                    EnumSet.allOf(FilePurpose.class), fileChecks.stream().map(FileCheck::purpose).toList()));
        }
        return byPurpose;
    }
}
