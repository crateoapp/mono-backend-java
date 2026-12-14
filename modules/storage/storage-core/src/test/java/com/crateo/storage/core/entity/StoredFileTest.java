package com.crateo.storage.core.entity;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_SIZE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;
import static com.crateo.storage.core.StorageTestFixtures.BLANK;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.NOW;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.STORED_BY;
import static com.crateo.storage.core.StorageTestFixtures.assertValidationFailure;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.FIELD_SHA256;
import static com.crateo.storage.core.constant.FileConstants.MAX_CONTENT_TYPE_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredFile}: the constructor's checks, its getters, and defensive copies of the digest.
 */
class StoredFileTest {

    private static final UUID ID = Ids.newId();
    private static final long SIZE_BYTES = 2048L;
    private static final long NO_BYTES = 0L;
    private static final byte[] SHA256 = new byte[SHA_256_BYTES];
    private static final byte[] SHORT_SHA256 = new byte[SHA_256_BYTES - 1];
    private static final String CONTENT_TYPE_CHARACTER = "a";
    private static final byte CHANGED_BYTE = 7;

    /**
     * Verifies a new record keeps every value, is new, and is not deleted.
     */
    @Test
    void keepsValues() {
        StoredFile storedFile = storedFile(CONTENT_TYPE_PNG, SIZE_BYTES, SHA256);

        assertThat(storedFile.getId()).isEqualTo(ID);
        assertThat(storedFile.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(storedFile.getPurpose()).isEqualTo(PURPOSE);
        assertThat(storedFile.getContentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(storedFile.getSizeBytes()).isEqualTo(SIZE_BYTES);
        assertThat(storedFile.getSha256()).isEqualTo(SHA256);
        assertThat(storedFile.getCreatedBy()).isEqualTo(STORED_BY);
        assertThat(storedFile.getCreatedAt()).isEqualTo(NOW);
        assertThat(storedFile.getDeletedAt()).isNull();
        assertThat(storedFile.isNew()).isTrue();
    }

    /**
     * Verifies the digest is copied in and out, so neither the caller's array nor a returned one can change it.
     */
    @Test
    void copiesTheDigest() {
        byte[] sha256 = new byte[SHA_256_BYTES];
        StoredFile storedFile = storedFile(CONTENT_TYPE_PNG, SIZE_BYTES, sha256);

        sha256[0] = CHANGED_BYTE;
        storedFile.getSha256()[0] = CHANGED_BYTE;

        assertThat(storedFile.getSha256()).isEqualTo(SHA256);
    }

    /**
     * Verifies a content type exactly {@code MAX_CONTENT_TYPE_LENGTH} long, and a one-byte file, are accepted.
     */
    @Test
    void acceptsBounds() {
        String longest = CONTENT_TYPE_CHARACTER.repeat(MAX_CONTENT_TYPE_LENGTH);

        assertThat(storedFile(longest, MIN_FILE_BYTES, SHA256).getContentType()).isEqualTo(longest);
        assertThat(storedFile(CONTENT_TYPE_PNG, MIN_FILE_BYTES, SHA256).getSizeBytes()).isEqualTo(MIN_FILE_BYTES);
    }

    /**
     * Verifies each {@code null} argument is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new StoredFile(null, NOW, STORED_BY, BUSINESS_ID, PURPOSE, CONTENT_TYPE_PNG,
                SIZE_BYTES, SHA256), String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new StoredFile(ID, null, STORED_BY, BUSINESS_ID, PURPOSE, CONTENT_TYPE_PNG,
                SIZE_BYTES, SHA256), String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new StoredFile(ID, NOW, null, BUSINESS_ID, PURPOSE, CONTENT_TYPE_PNG,
                SIZE_BYTES, SHA256), String.format(MSG_REQUIRED, FIELD_CREATED_BY));
        assertValidationFailure(() -> new StoredFile(ID, NOW, STORED_BY, null, PURPOSE, CONTENT_TYPE_PNG,
                SIZE_BYTES, SHA256), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new StoredFile(ID, NOW, STORED_BY, BUSINESS_ID, null, CONTENT_TYPE_PNG,
                SIZE_BYTES, SHA256), String.format(MSG_REQUIRED, FIELD_PURPOSE));
        assertValidationFailure(() -> storedFile(CONTENT_TYPE_PNG, SIZE_BYTES, null),
                String.format(MSG_REQUIRED, FIELD_SHA256));
    }

    /**
     * Verifies a blank or too long content type, an empty file and a digest of the wrong length are rejected.
     */
    @Test
    void rejectsInvalidValues() {
        int tooLong = MAX_CONTENT_TYPE_LENGTH + 1;

        assertValidationFailure(() -> storedFile(BLANK, SIZE_BYTES, SHA256),
                String.format(MSG_BLANK, FIELD_CONTENT_TYPE));
        assertValidationFailure(() -> storedFile(CONTENT_TYPE_CHARACTER.repeat(tooLong), SIZE_BYTES, SHA256),
                String.format(MSG_MAX_LENGTH, FIELD_CONTENT_TYPE, MAX_CONTENT_TYPE_LENGTH, tooLong));
        assertValidationFailure(() -> storedFile(CONTENT_TYPE_PNG, NO_BYTES, SHA256),
                String.format(MSG_AT_LEAST, FIELD_SIZE_BYTES, MIN_FILE_BYTES, NO_BYTES));
        assertValidationFailure(() -> storedFile(CONTENT_TYPE_PNG, SIZE_BYTES, SHORT_SHA256),
                String.format(MSG_BETWEEN, FIELD_SHA256, SHA_256_BYTES, SHA_256_BYTES, SHORT_SHA256.length));
    }

    /**
     * Builds a record of {@code ID} for {@code BUSINESS_ID}'s logo.
     *
     * @param contentType the content type
     * @param sizeBytes   the size
     * @param sha256      the digest
     * @return the record
     */
    private static StoredFile storedFile(String contentType, long sizeBytes, byte[] sha256) {
        return new StoredFile(ID, NOW, STORED_BY, BUSINESS_ID, PURPOSE, contentType, sizeBytes, sha256);
    }
}
