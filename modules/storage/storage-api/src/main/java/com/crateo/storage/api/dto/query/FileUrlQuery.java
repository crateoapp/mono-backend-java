package com.crateo.storage.api.dto.query;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_FILE_ID;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.enums.FilePurpose;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Asks for the link to file {@code fileId} of business {@code businessId}, stored for {@code purpose}.
 *
 * @param businessId the business that owns the file
 * @param fileId     the file
 * @param purpose    the purpose it was stored for, which decides whether its link is public or signed
 */
public record FileUrlQuery(@NotNull UUID businessId, @NotNull UUID fileId, @NotNull FilePurpose purpose) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when any component is null
     */
    public FileUrlQuery {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(fileId, FIELD_FILE_ID);
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
    }
}
