package com.crateo.storage.core.model;

import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT_TYPE;
import static com.crateo.storage.core.constant.FileConstants.FIELD_VISIBILITY;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.core.enums.FileVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * A file its purpose's {@code FileCheck} accepted.
 *
 * @param contentType the type read from its bytes, e.g. {@code image/png}
 * @param visibility  its purpose's visibility
 */
public record CheckedFile(@NotBlank String contentType, @NotNull FileVisibility visibility) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code contentType} is blank or
     *                         {@code visibility} is null
     */
    public CheckedFile {
        Guards.requireNotBlank(contentType, FIELD_CONTENT_TYPE);
        Guards.requireNonNull(visibility, FIELD_VISIBILITY);
    }
}
