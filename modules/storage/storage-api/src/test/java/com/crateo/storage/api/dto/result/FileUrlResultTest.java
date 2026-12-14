package com.crateo.storage.api.dto.result;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.storage.api.StorageApiConstants.FIELD_URL;
import static com.crateo.storage.api.StorageApiConstants.FILE_URL_RESULT_TO_STRING_FORMAT;
import static com.crateo.storage.api.StorageApiTestFixtures.BLANK;
import static com.crateo.storage.api.StorageApiTestFixtures.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code FileUrlResult}: a link is required, its expiry is optional, and {@code toString} never shows
 * the link.
 */
class FileUrlResultTest {

    private static final String URL = "https://crateo-files.s3.af-south-1.amazonaws.com/public/a/b";
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-14T10:15:00Z");

    /**
     * Verifies a signed link keeps its expiry, and a public link has none.
     */
    @Test
    void keepsComponents() {
        FileUrlResult signed = new FileUrlResult(URL, EXPIRES_AT);
        FileUrlResult permanent = new FileUrlResult(URL, null);

        assertThat(signed.url()).isEqualTo(URL);
        assertThat(signed.expiresAt()).isEqualTo(EXPIRES_AT);
        assertThat(permanent.expiresAt()).isNull();
    }

    /**
     * Verifies a blank link is rejected with {@code MSG_BLANK}.
     */
    @Test
    void rejectsBlankUrl() {
        assertValidationFailure(() -> new FileUrlResult(BLANK, EXPIRES_AT), String.format(MSG_BLANK, FIELD_URL));
    }

    /**
     * Verifies {@code toString} masks the link and shows only the expiry.
     */
    @Test
    void toStringMasksTheUrl() {
        assertThat(new FileUrlResult(URL, EXPIRES_AT))
                .hasToString(String.format(FILE_URL_RESULT_TO_STRING_FORMAT, EXPIRES_AT));
    }
}
