package com.crateo.storage.core.entity;

import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.NOW;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.STORED_BY;
import static com.crateo.storage.core.StorageTestFixtures.assertValidationFailure;
import static com.crateo.storage.core.StorageTestFixtures.fileRecord;
import static com.crateo.storage.core.StorageTestFixtures.storeCommand;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.FIELD_FILE_RECORD;
import static com.crateo.storage.core.constant.FileConstants.FIELD_SHA256;
import static com.crateo.storage.core.constant.FileConstants.MAX_CONTENT_TYPE_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.core.model.FileRecord;
import com.crateo.storage.core.model.StoreFileFingerprint;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredFile}: built from a {@code FileRecord}, its checks, its getters, and defensive copies
 * of the digest.
 */
class StoredFileTest {

    private static final UUID ID = Ids.newId();
    private static final byte[] CONTENT = {1, 2, 3};
    private static final String CONTENT_TYPE_CHARACTER = "a";
    /** A digest one byte long, in hex. */
    private static final String SHORT_SHA256_HEX = "ab";
    private static final int HEX_DIGITS_PER_BYTE = 2;
    private static final byte CHANGED_BYTE = 7;

    /**
     * Verifies a new record takes its ID and type from the record, its business, purpose, user and size from the
     * command, and its digest from the fingerprint; it is new and not deleted.
     */
    @Test
    void takesValuesFromTheFileRecord() {
        StoredFile storedFile = new StoredFile(fileRecord(ID, CONTENT_TYPE_PNG, CONTENT), NOW);

        assertThat(storedFile.getId()).isEqualTo(ID);
        assertThat(storedFile.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(storedFile.getPurpose()).isEqualTo(PURPOSE);
        assertThat(storedFile.getContentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(storedFile.getSizeBytes()).isEqualTo(CONTENT.length);
        assertThat(storedFile.getSha256()).isEqualTo(Sha256.digest(CONTENT));
        assertThat(storedFile.getCreatedBy()).isEqualTo(STORED_BY);
        assertThat(storedFile.getCreatedAt()).isEqualTo(NOW);
        assertThat(storedFile.getDeletedAt()).isNull();
        assertThat(storedFile.isNew()).isTrue();
    }

    /**
     * Verifies a returned digest is a copy, so changing it leaves the record's own.
     */
    @Test
    void copiesTheDigestOut() {
        StoredFile storedFile = new StoredFile(fileRecord(ID, CONTENT_TYPE_PNG, CONTENT), NOW);

        storedFile.getSha256()[0] = CHANGED_BYTE;

        assertThat(storedFile.getSha256()).isEqualTo(Sha256.digest(CONTENT));
    }

    /**
     * Verifies a content type exactly {@code MAX_CONTENT_TYPE_LENGTH} long is accepted.
     */
    @Test
    void acceptsTheLongestContentType() {
        String longest = CONTENT_TYPE_CHARACTER.repeat(MAX_CONTENT_TYPE_LENGTH);

        assertThat(new StoredFile(fileRecord(ID, longest, CONTENT), NOW).getContentType()).isEqualTo(longest);
    }

    /**
     * Verifies a {@code null} record or time is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        FileRecord fileRecord = fileRecord(ID, CONTENT_TYPE_PNG, CONTENT);

        assertValidationFailure(() -> new StoredFile(null, NOW), String.format(MSG_REQUIRED, FIELD_FILE_RECORD));
        assertValidationFailure(() -> new StoredFile(fileRecord, null), String.format(MSG_REQUIRED, FIELD_NOW));
    }

    /**
     * Verifies a content type over {@code MAX_CONTENT_TYPE_LENGTH}, and a digest of the wrong length, are rejected.
     */
    @Test
    void rejectsInvalidValues() {
        int tooLong = MAX_CONTENT_TYPE_LENGTH + 1;
        FileRecord longType = fileRecord(ID, CONTENT_TYPE_CHARACTER.repeat(tooLong), CONTENT);
        StoreFileCommand command = storeCommand(CONTENT);
        FileRecord shortDigest = new FileRecord(ID, CONTENT_TYPE_PNG,
                new StoreFileFingerprint(BUSINESS_ID, PURPOSE, STORED_BY, SHORT_SHA256_HEX), command);
        int shortLength = SHORT_SHA256_HEX.length() / HEX_DIGITS_PER_BYTE;

        assertValidationFailure(() -> new StoredFile(longType, NOW),
                String.format(MSG_MAX_LENGTH, FIELD_CONTENT_TYPE, MAX_CONTENT_TYPE_LENGTH, tooLong));
        assertValidationFailure(() -> new StoredFile(shortDigest, NOW),
                String.format(MSG_BETWEEN, FIELD_SHA256, SHA_256_BYTES, SHA_256_BYTES, shortLength));
    }
}
