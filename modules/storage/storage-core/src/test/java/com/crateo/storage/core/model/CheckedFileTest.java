package com.crateo.storage.core.model;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.core.StorageTestFixtures.BLANK;
import static com.crateo.storage.core.StorageTestFixtures.assertValidationFailure;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.FIELD_VISIBILITY;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.storage.core.enums.FileVisibility;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code CheckedFile}'s checks: a content type and a visibility.
 */
class CheckedFileTest {

    /**
     * Verifies a valid file keeps its components.
     */
    @Test
    void keepsComponents() {
        CheckedFile checked = new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC);

        assertThat(checked.contentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(checked.visibility()).isEqualTo(FileVisibility.PUBLIC);
    }

    /**
     * Verifies a blank content type and a {@code null} visibility are rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidComponents() {
        assertValidationFailure(() -> new CheckedFile(BLANK, FileVisibility.PUBLIC),
                String.format(MSG_BLANK, FIELD_CONTENT_TYPE));
        assertValidationFailure(() -> new CheckedFile(CONTENT_TYPE_PNG, null),
                String.format(MSG_REQUIRED, FIELD_VISIBILITY));
    }
}
