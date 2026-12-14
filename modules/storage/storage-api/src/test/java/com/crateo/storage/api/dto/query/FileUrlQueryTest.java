package com.crateo.storage.api.dto.query;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.BUSINESS_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.FILE_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.storage.api.enums.FilePurpose;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code FileUrlQuery}'s checks: every component is required.
 */
class FileUrlQueryTest {

    private static final FilePurpose PURPOSE = FilePurpose.BUSINESS_LOGO;

    /**
     * Verifies a valid query keeps every component as given.
     */
    @Test
    void keepsComponents() {
        FileUrlQuery query = new FileUrlQuery(BUSINESS_ID, FILE_ID, PURPOSE);

        assertThat(query.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(query.fileId()).isEqualTo(FILE_ID);
        assertThat(query.purpose()).isEqualTo(PURPOSE);
    }

    /**
     * Verifies each {@code null} component is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new FileUrlQuery(null, FILE_ID, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new FileUrlQuery(BUSINESS_ID, null, PURPOSE),
                String.format(MSG_REQUIRED, FIELD_FILE_ID));
        assertValidationFailure(() -> new FileUrlQuery(BUSINESS_ID, FILE_ID, null),
                String.format(MSG_REQUIRED, FIELD_PURPOSE));
    }
}
