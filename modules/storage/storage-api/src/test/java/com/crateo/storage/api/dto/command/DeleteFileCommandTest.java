package com.crateo.storage.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.BUSINESS_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.FILE_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.KEY;
import static com.crateo.storage.api.StorageApiTestFixtures.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.storage.api.enums.FilePurpose;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code DeleteFileCommand}'s checks: every component is required.
 */
class DeleteFileCommandTest {

    private static final FilePurpose PURPOSE = FilePurpose.BUSINESS_LOGO;

    /**
     * Verifies a valid command keeps every component as given.
     */
    @Test
    void keepsComponents() {
        DeleteFileCommand command = new DeleteFileCommand(KEY, BUSINESS_ID, FILE_ID, PURPOSE);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(command.fileId()).isEqualTo(FILE_ID);
        assertThat(command.purpose()).isEqualTo(PURPOSE);
    }

    /**
     * Verifies each {@code null} component is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new DeleteFileCommand(null, BUSINESS_ID, FILE_ID, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new DeleteFileCommand(KEY, null, FILE_ID, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new DeleteFileCommand(KEY, BUSINESS_ID, null, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_FILE_ID));
        assertValidationFailure(() -> new DeleteFileCommand(KEY, BUSINESS_ID, FILE_ID, null),
                String.format(MSG_REQUIRED, FIELD_PURPOSE));
    }
}
