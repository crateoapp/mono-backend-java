package com.crateo.storage.core.service.impl;

import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.KEY;
import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.StorageTestFixtures.storeCommand;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.MSG_FILE_CHECKS_MISMATCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.api.StorageErrorCode;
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
import com.crateo.storage.core.util.ObjectKeys;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@code StoredFileServiceImpl}: one check per purpose, the store flow (check, upload, save), cleanup
 * of the uploaded object on a repeat or a failed save, links by visibility, and delete.
 */
class StoredFileServiceImplTest {

    private static final String DETAIL = "refused";
    private static final String PUBLIC_URL = "https://crateo-files.s3.af-south-1.amazonaws.com/public/a/b";
    private static final String SIGNED_URL = "https://crateo-files.s3.af-south-1.amazonaws.com/private/a/b?sig";
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-14T10:15:00Z");
    private static final int TWICE = 2;

    private final ObjectStore objectStore = mock(ObjectStore.class);
    private final StoredFileRecordService storedFileRecordService = mock(StoredFileRecordService.class);
    private final FileCheck fileCheck = fileCheck(FileVisibility.PUBLIC);
    private final StoredFileServiceImpl storedFileServiceImpl =
            new StoredFileServiceImpl(objectStore, storedFileRecordService, List.of(fileCheck));
    private final StoreFileCommand command = storeCommand(png(LOGO_SIDE, LOGO_SIDE));
    private final UUID fileId = Ids.newId();

    /**
     * Verifies startup fails without a check for every purpose, or with two for one.
     */
    @Test
    void requiresOneCheckPerPurpose() {
        List<FileCheck> doubled = List.of(fileCheck, fileCheck(FileVisibility.PUBLIC));

        assertThatThrownBy(() -> new StoredFileServiceImpl(objectStore, storedFileRecordService, List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_FILE_CHECKS_MISMATCH, EnumSet.allOf(FilePurpose.class), List.of()));
        assertThatThrownBy(() -> new StoredFileServiceImpl(objectStore, storedFileRecordService, doubled))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_FILE_CHECKS_MISMATCH, EnumSet.allOf(FilePurpose.class),
                        List.of(PURPOSE, PURPOSE)));
    }

    /**
     * Verifies {@code store} uploads the checked content under the public key of a new file, then saves a row with
     * the command's fingerprint, and returns the saved result without deleting anything.
     */
    @Test
    void storesUploadsThenSaves() {
        when(storedFileRecordService.save(any(FileRecord.class))).thenAnswer(invocation -> resultOf(invocation
                .getArgument(0, FileRecord.class).fileId()));

        StoredFileResult result = storedFileServiceImpl.store(command);

        FileRecord saved = savedRecord();
        String key = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, saved.fileId());
        verify(objectStore).put(key, new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC), command.content());
        assertThat(saved.contentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(saved.command()).isEqualTo(command);
        assertThat(saved.fingerprint()).isEqualTo(StoreFileFingerprint.of(command, Sha256.digest(command.content())));
        assertThat(result).isEqualTo(resultOf(saved.fileId()));
        verify(objectStore, never()).delete(anyString());
    }

    /**
     * Verifies a repeat, whose save returns the first call's file, deletes the object this call uploaded and returns
     * the first result.
     */
    @Test
    void repeatDeletesItsUpload() {
        StoredFileResult first = resultOf(fileId);
        when(storedFileRecordService.save(any(FileRecord.class))).thenReturn(first);

        StoredFileResult result = storedFileServiceImpl.store(command);

        String uploadedKey = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, savedRecord().fileId());
        assertThat(result).isSameAs(first);
        verify(objectStore).delete(uploadedKey);
    }

    /**
     * Verifies a repeat still returns the first result when deleting its upload fails; the object is left as an
     * orphan.
     */
    @Test
    void repeatKeepsItsResultWhenTheDeleteFails() {
        StoredFileResult first = resultOf(fileId);
        when(storedFileRecordService.save(any(FileRecord.class))).thenReturn(first);
        doThrow(new IllegalStateException(DETAIL)).when(objectStore).delete(anyString());

        assertThat(storedFileServiceImpl.store(command)).isSameAs(first);
    }

    /**
     * Verifies a failed save deletes the uploaded object and rethrows the save's own failure, also when that delete
     * fails too.
     */
    @Test
    void failedSaveDeletesItsUploadAndRethrows() {
        CrateoException failure = new CrateoException(StorageErrorCode.FILE_INVALID, DETAIL);
        when(storedFileRecordService.save(any(FileRecord.class))).thenThrow(failure);

        assertThatThrownBy(() -> storedFileServiceImpl.store(command)).isSameAs(failure);
        String uploadedKey = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, savedRecord().fileId());
        verify(objectStore).delete(uploadedKey);

        doThrow(new IllegalStateException(DETAIL)).when(objectStore).delete(anyString());
        assertThatThrownBy(() -> storedFileServiceImpl.store(command)).isSameAs(failure);
    }

    /**
     * Verifies a file its check refuses is neither uploaded nor saved.
     */
    @Test
    void refusedFileIsNotUploaded() {
        CrateoException refused = new CrateoException(StorageErrorCode.FILE_TYPE_NOT_ALLOWED, DETAIL);
        when(fileCheck.check(command.content())).thenThrow(refused);

        assertThatThrownBy(() -> storedFileServiceImpl.store(command)).isSameAs(refused);
        verifyNoInteractions(objectStore, storedFileRecordService);
    }

    /**
     * Verifies a public purpose's link is the object's permanent public link.
     */
    @Test
    void publicPurposeGetsThePermanentLink() {
        FileUrlResult link = new FileUrlResult(PUBLIC_URL, null);
        when(objectStore.publicUrl(ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, fileId))).thenReturn(link);

        assertThat(storedFileServiceImpl.fileUrl(new FileUrlQuery(BUSINESS_ID, fileId, PURPOSE))).isSameAs(link);
        verify(objectStore, never()).presignGet(anyString());
    }

    /**
     * Verifies a private purpose's link is a signed link to its private key.
     */
    @Test
    void privatePurposeGetsASignedLink() {
        StoredFileServiceImpl privateService = new StoredFileServiceImpl(objectStore, storedFileRecordService,
                List.of(fileCheck(FileVisibility.PRIVATE)));
        FileUrlResult link = new FileUrlResult(SIGNED_URL, EXPIRES_AT);
        when(objectStore.presignGet(ObjectKeys.of(FileVisibility.PRIVATE, BUSINESS_ID, fileId))).thenReturn(link);

        assertThat(privateService.fileUrl(new FileUrlQuery(BUSINESS_ID, fileId, PURPOSE))).isSameAs(link);
        verify(objectStore, never()).publicUrl(anyString());
    }

    /**
     * Verifies {@code delete} marks the row, then deletes the object, whether or not this call marked it, so a retry
     * finishes a delete whose S3 call failed.
     */
    @Test
    void deleteMarksThenDeletesTheObject() {
        DeleteFileCommand deleteCommand = new DeleteFileCommand(KEY, BUSINESS_ID, fileId, PURPOSE);
        String key = ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, fileId);
        when(storedFileRecordService.markDeleted(BUSINESS_ID, fileId, PURPOSE)).thenReturn(true, false);

        storedFileServiceImpl.delete(deleteCommand);
        storedFileServiceImpl.delete(deleteCommand);

        verify(storedFileRecordService, times(TWICE)).markDeleted(BUSINESS_ID, fileId, PURPOSE);
        verify(objectStore, times(TWICE)).delete(key);
    }

    /**
     * Builds a logo check of {@code visibility} that accepts any content as a PNG.
     *
     * @param visibility the purpose's visibility
     * @return the check
     */
    private static FileCheck fileCheck(FileVisibility visibility) {
        FileCheck fileCheck = mock(FileCheck.class);
        when(fileCheck.purpose()).thenReturn(PURPOSE);
        when(fileCheck.visibility()).thenReturn(visibility);
        when(fileCheck.check(any(byte[].class))).thenReturn(new CheckedFile(CONTENT_TYPE_PNG, visibility));
        return fileCheck;
    }

    /**
     * Builds the result of saving file {@code id} with the command's content.
     *
     * @param id the file
     * @return the result
     */
    private StoredFileResult resultOf(UUID id) {
        return new StoredFileResult(id, CONTENT_TYPE_PNG, command.content().length);
    }

    /**
     * Returns the record handed to the last save.
     *
     * @return the record
     */
    private FileRecord savedRecord() {
        ArgumentCaptor<FileRecord> fileRecord = ArgumentCaptor.forClass(FileRecord.class);
        verify(storedFileRecordService, atLeastOnce()).save(fileRecord.capture());
        return fileRecord.getValue();
    }
}
