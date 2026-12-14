package com.crateo.storage.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.CLOCK;
import static com.crateo.storage.core.StorageTestFixtures.KEY;
import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.NOW;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.STORED_BY;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.StorageTestFixtures.storeCommand;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.OPERATION_STORE_FILE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.dto.result.StoredFileResult;
import com.crateo.storage.core.entity.StoredFile;
import com.crateo.storage.core.model.FileRecord;
import com.crateo.storage.core.model.StoreFileFingerprint;
import com.crateo.storage.core.repo.StoredFileRepo;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@code StoredFileRecordServiceImpl}: the row is saved once per key through
 * {@code CommandIdempotency}, keyed on the fingerprint, and {@code markDeleted} reports whether a row changed.
 */
class StoredFileRecordServiceImplTest {

    private static final int ONE_ROW = 1;
    /** Position of {@code work} among {@code CommandIdempotency.call}'s arguments. */
    private static final int WORK_ARGUMENT = 4;

    private final StoredFileRepo storedFileRepo = mock(StoredFileRepo.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final StoredFileRecordServiceImpl storedFileRecordServiceImpl =
            new StoredFileRecordServiceImpl(CLOCK, storedFileRepo, commandIdempotency);
    private final StoreFileCommand command = storeCommand(png(LOGO_SIDE, LOGO_SIDE));
    private final byte[] sha256 = Sha256.digest(command.content());
    private final StoreFileFingerprint fingerprint = StoreFileFingerprint.of(command, sha256);
    private final UUID fileId = Ids.newId();

    /**
     * Verifies {@code save} runs under {@code OPERATION_STORE_FILE} and the command's key, compared by its
     * fingerprint, and writes the row with every value of the file and the command.
     */
    @Test
    @SuppressWarnings("unchecked")
    void savesTheRowOncePerKey() {
        when(commandIdempotency.call(eq(OPERATION_STORE_FILE), eq(KEY), eq(fingerprint), eq(StoredFileResult.class),
                any(Supplier.class)))
                .thenAnswer(invocation -> invocation.getArgument(WORK_ARGUMENT, Supplier.class).get());

        StoredFileResult result =
                storedFileRecordServiceImpl.save(new FileRecord(fileId, CONTENT_TYPE_PNG, fingerprint, command));

        ArgumentCaptor<StoredFile> saved = ArgumentCaptor.forClass(StoredFile.class);
        verify(storedFileRepo).save(saved.capture());
        StoredFile storedFile = saved.getValue();
        assertThat(storedFile.getId()).isEqualTo(fileId);
        assertThat(storedFile.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(storedFile.getPurpose()).isEqualTo(PURPOSE);
        assertThat(storedFile.getContentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(storedFile.getSizeBytes()).isEqualTo(command.content().length);
        assertThat(storedFile.getSha256()).isEqualTo(sha256);
        assertThat(storedFile.getCreatedBy()).isEqualTo(STORED_BY);
        assertThat(storedFile.getCreatedAt()).isEqualTo(NOW);
        assertThat(result).isEqualTo(new StoredFileResult(fileId, CONTENT_TYPE_PNG, command.content().length));
    }

    /**
     * Verifies {@code markDeleted} is {@code true} when the update changed the row, {@code false} when it did not.
     */
    @Test
    void markDeletedReportsWhetherARowChanged() {
        when(storedFileRepo.markDeleted(fileId, NOW, PURPOSE.name(), BUSINESS_ID))
                .thenReturn(ONE_ROW, NO_ROWS_CHANGED);

        assertThat(storedFileRecordServiceImpl.markDeleted(BUSINESS_ID, fileId, PURPOSE)).isTrue();
        assertThat(storedFileRecordServiceImpl.markDeleted(BUSINESS_ID, fileId, PURPOSE)).isFalse();
    }
}
