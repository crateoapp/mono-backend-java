package com.crateo.storage.api.dto.result;

import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;
import static com.crateo.storage.api.StorageApiConstants.FIELD_SIZE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;
import static com.crateo.storage.api.StorageApiTestFixtures.BLANK;
import static com.crateo.storage.api.StorageApiTestFixtures.CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiTestFixtures.FILE_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoredFileResult}'s checks: a file ID, a content type and at least one byte.
 */
class StoredFileResultTest {

    private static final long SIZE_BYTES = 1024L;
    private static final long NO_BYTES = 0L;

    /**
     * Verifies a valid result keeps every component as given, down to a one-byte file.
     */
    @Test
    void keepsComponents() {
        StoredFileResult result = new StoredFileResult(FILE_ID, CONTENT_TYPE, SIZE_BYTES);

        assertThat(result.fileId()).isEqualTo(FILE_ID);
        assertThat(result.contentType()).isEqualTo(CONTENT_TYPE);
        assertThat(result.sizeBytes()).isEqualTo(SIZE_BYTES);
        assertThat(new StoredFileResult(FILE_ID, CONTENT_TYPE, MIN_FILE_BYTES).sizeBytes()).isEqualTo(MIN_FILE_BYTES);
    }

    /**
     * Verifies a {@code null} file ID, a blank content type and an empty size are rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidComponents() {
        assertValidationFailure(() -> new StoredFileResult(null, CONTENT_TYPE, SIZE_BYTES),
                String.format(MSG_REQUIRED, FIELD_FILE_ID));
        assertValidationFailure(() -> new StoredFileResult(FILE_ID, BLANK, SIZE_BYTES),
                String.format(MSG_BLANK, FIELD_CONTENT_TYPE));
        assertValidationFailure(() -> new StoredFileResult(FILE_ID, CONTENT_TYPE, NO_BYTES),
                String.format(MSG_AT_LEAST, FIELD_SIZE_BYTES, MIN_FILE_BYTES, NO_BYTES));
    }
}
