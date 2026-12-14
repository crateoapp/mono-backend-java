package com.crateo.storage.core.model;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;
import static com.crateo.storage.core.StorageTestFixtures.BLANK;
import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.assertValidationFailure;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.StorageTestFixtures.storeCommand;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.FileConstants.FIELD_COMMAND;
import static com.crateo.storage.core.constant.FileConstants.FIELD_FINGERPRINT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code FileRecord}'s checks: every component is required, the content type not blank.
 */
class FileRecordTest {

    private static final UUID FILE_ID = Ids.newId();
    private static final StoreFileCommand COMMAND = storeCommand(png(LOGO_SIDE, LOGO_SIDE));
    private static final StoreFileFingerprint FINGERPRINT =
            StoreFileFingerprint.of(COMMAND, Sha256.digest(COMMAND.content()));

    /**
     * Verifies a valid record keeps its components.
     */
    @Test
    void keepsComponents() {
        FileRecord fileRecord = new FileRecord(FILE_ID, CONTENT_TYPE_PNG, FINGERPRINT, COMMAND);

        assertThat(fileRecord.fileId()).isEqualTo(FILE_ID);
        assertThat(fileRecord.contentType()).isEqualTo(CONTENT_TYPE_PNG);
        assertThat(fileRecord.fingerprint()).isEqualTo(FINGERPRINT);
        assertThat(fileRecord.command()).isEqualTo(COMMAND);
    }

    /**
     * Verifies each {@code null} component, and a blank content type, are rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidComponents() {
        assertValidationFailure(() -> new FileRecord(null, CONTENT_TYPE_PNG, FINGERPRINT, COMMAND),
                String.format(MSG_REQUIRED, FIELD_FILE_ID));
        assertValidationFailure(() -> new FileRecord(FILE_ID, BLANK, FINGERPRINT, COMMAND),
                String.format(MSG_BLANK, FIELD_CONTENT_TYPE));
        assertValidationFailure(() -> new FileRecord(FILE_ID, CONTENT_TYPE_PNG, null, COMMAND),
                String.format(MSG_REQUIRED, FIELD_FINGERPRINT));
        assertValidationFailure(() -> new FileRecord(FILE_ID, CONTENT_TYPE_PNG, FINGERPRINT, null),
                String.format(MSG_REQUIRED, FIELD_COMMAND));
    }
}
