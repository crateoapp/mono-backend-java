package com.crateo.storage.api.dto.result;

import static com.crateo.storage.api.StorageApiConstants.FIELD_URL;
import static com.crateo.storage.api.StorageApiConstants.FILE_URL_RESULT_TO_STRING_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A link to a file: a permanent public link, or a signed one that works until {@code expiresAt}. A signed link grants
 * access to whoever holds it, so the link is never logged.
 *
 * @param url       the link
 * @param expiresAt when a signed link stops working; {@code null} for a public link, which never expires
 */
public record FileUrlResult(@NotBlank String url, @Nullable Instant expiresAt) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code url} is blank
     */
    public FileUrlResult {
        Guards.requireNotBlank(url, FIELD_URL);
    }

    /**
     * Describes the result without the link.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(FILE_URL_RESULT_TO_STRING_FORMAT, expiresAt);
    }
}
