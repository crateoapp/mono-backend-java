package com.crateo.storage.core.model;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.storage.api.StorageApiConstants.FIELD_STORED_BY;
import static com.crateo.storage.core.constant.FileConstants.FIELD_SHA256;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.enums.FilePurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.HexFormat;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * What {@code CommandIdempotency} compares to tell a repeat from a different command under the same key: the
 * command's parts and its content's SHA-256, never the content itself, which may be megabytes.
 *
 * @param businessId the business
 * @param purpose    the purpose
 * @param storedBy   the user
 * @param sha256Hex  the SHA-256 of the content, in hex
 */
public record StoreFileFingerprint(
        @NotNull UUID businessId,
        @NotNull FilePurpose purpose,
        @NotNull UUID storedBy,
        @NotBlank String sha256Hex
) {

    /**
     * Validates the record.
     *
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a component is null or {@code sha256Hex} is
     *                         blank
     */
    public StoreFileFingerprint {
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(purpose, FIELD_PURPOSE);
        Guards.requireNonNull(storedBy, FIELD_STORED_BY);
        Guards.requireNotBlank(sha256Hex, FIELD_SHA256);
    }

    /**
     * Fingerprints {@code command}, whose content hashes to {@code sha256}.
     *
     * @param command the command
     * @param sha256  the SHA-256 of its content
     * @return the fingerprint
     */
    public static @NonNull StoreFileFingerprint of(@NotNull StoreFileCommand command, @NotNull byte[] sha256) {
        return new StoreFileFingerprint(command.businessId(), command.purpose(), command.storedBy(),
                HexFormat.of().formatHex(sha256));
    }
}
