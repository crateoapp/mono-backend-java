package com.crateo.storage.core.repo;

import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.NOW;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.STORED_BY;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import com.crateo.storage.core.entity.StoredFile;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code StoredFileRepo} against the real storage schema; starting the database also validates the
 * {@code StoredFile} mapping against changeSet {@code storage-001-create-stored-file}. Covers the round trip and the
 * conditional {@code markDeleted}, which changes only the business's own file of the given purpose, once.
 */
@Tag(INTEGRATION)
class StoredFileRepoIntegrationTest {

    private static final int ONE_ROW = 1;
    private static final long SIZE_BYTES = 2048L;
    private static final byte DIGEST_BYTE = 7;
    private static final Instant LATER = NOW.plusSeconds(60);
    /** A purpose no file here was stored for. */
    private static final String OTHER_PURPOSE = "INVOICE_PDF";

    private final ModuleDatabase moduleDatabase = StorageDatabase.get();
    private final StoredFileRepo storedFileRepo = moduleDatabase.repository(StoredFileRepo.class);
    private final TenantId tenant = TenantId.of(BUSINESS_ID);

    /**
     * Empties {@code stored_file}, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a file saved in its business's scope, as {@code LocalStorageApi} runs it, reads back with every column
     * intact and not deleted.
     */
    @Test
    void saveInItsTenantScopeRoundTrips() {
        byte[] sha256 = digest();
        UUID id = saved(sha256);

        StoredFile found = read(id);

        assertThat(found.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(found.getPurpose()).isEqualTo(PURPOSE);
        assertThat(found.getContentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(found.getSizeBytes()).isEqualTo(SIZE_BYTES);
        assertThat(found.getSha256()).isEqualTo(sha256);
        assertThat(found.getCreatedBy()).isEqualTo(STORED_BY);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getDeletedAt()).isNull();
        assertThat(found.isNew()).isFalse();
    }

    /**
     * Verifies {@code markDeleted} marks a file once: the first call records the time, a second changes nothing and
     * keeps it.
     */
    @Test
    void markDeletedMarksOnce() {
        UUID id = saved(digest());

        int first = markDeleted(id, NOW, PURPOSE.name());
        int second = markDeleted(id, LATER, PURPOSE.name());

        assertThat(first).isEqualTo(ONE_ROW);
        assertThat(second).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(id).getDeletedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code markDeleted} leaves a file alone for another purpose, an unknown ID, or another business.
     */
    @Test
    void markDeletedSkipsOtherPurposesFilesAndBusinesses() {
        UUID id = saved(digest());
        UUID otherBusiness = Ids.newId();

        assertThat(markDeleted(id, NOW, OTHER_PURPOSE)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(markDeleted(Ids.newId(), NOW, PURPOSE.name())).isEqualTo(NO_ROWS_CHANGED);
        assertThat(moduleDatabase.inTransaction(TenantId.of(otherBusiness),
                () -> storedFileRepo.markDeleted(id, NOW, PURPOSE.name(), otherBusiness))).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(id).getDeletedAt()).isNull();
    }

    /**
     * Saves a logo of {@code BUSINESS_ID} with {@code sha256}, in the business's scope.
     *
     * @param sha256 the digest
     * @return the file's ID
     */
    private UUID saved(byte[] sha256) {
        UUID id = Ids.newId();
        moduleDatabase.inTransaction(tenant, () -> storedFileRepo.save(
                new StoredFile(id, NOW, STORED_BY, BUSINESS_ID, PURPOSE, CONTENT_TYPE_PNG, SIZE_BYTES, sha256)));
        return id;
    }

    /**
     * Marks file {@code id} of {@code BUSINESS_ID} deleted at {@code now}, in the business's scope.
     *
     * @param id      the file
     * @param now     the deletion time
     * @param purpose the purpose to match
     * @return the rows changed
     */
    private int markDeleted(UUID id, Instant now, String purpose) {
        return moduleDatabase.inTransaction(tenant, () -> storedFileRepo.markDeleted(id, now, purpose, BUSINESS_ID));
    }

    /**
     * Reads file {@code id}, across businesses.
     *
     * @param id the file
     * @return the file
     */
    private StoredFile read(UUID id) {
        return moduleDatabase.inTransaction(() -> storedFileRepo.findById(id)).orElseThrow();
    }

    /**
     * Returns a full-length digest.
     *
     * @return the digest
     */
    private static byte[] digest() {
        byte[] sha256 = new byte[SHA_256_BYTES];
        Arrays.fill(sha256, DIGEST_BYTE);
        return sha256;
    }
}
