package com.crateo.storage.api;

import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_CONTENT_TOO_LARGE;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNPROCESSABLE_CONTENT;
import static com.crateo.platform.contracts.error.ErrorConstants.HTTP_UNSUPPORTED_MEDIA_TYPE;
import static com.crateo.storage.api.StorageApiConstants.STORAGE_ERROR_MODULE;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Unit tests for {@code StorageErrorCode}: every code belongs to StorageModule and maps to its HTTP status.
 */
class StorageErrorCodeTest {

    /**
     * Verifies every code reports the {@code STORAGE} module.
     *
     * @param errorCode the code
     */
    @ParameterizedTest
    @EnumSource(StorageErrorCode.class)
    void belongsToStorage(StorageErrorCode errorCode) {
        assertThat(errorCode.module()).isEqualTo(STORAGE_ERROR_MODULE);
    }

    /**
     * Verifies each code's HTTP status.
     */
    @Test
    void mapsHttpStatuses() {
        assertThat(StorageErrorCode.FILE_TOO_LARGE.httpStatus()).isEqualTo(HTTP_CONTENT_TOO_LARGE);
        assertThat(StorageErrorCode.FILE_TYPE_NOT_ALLOWED.httpStatus()).isEqualTo(HTTP_UNSUPPORTED_MEDIA_TYPE);
        assertThat(StorageErrorCode.FILE_INVALID.httpStatus()).isEqualTo(HTTP_UNPROCESSABLE_CONTENT);
    }
}
