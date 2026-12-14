package com.crateo.storage.core.model;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.storage.api.StorageApiConstants.FIELD_STORED_BY;
import static com.crateo.storage.core.StorageTestFixtures.BLANK;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.LOGO_SIDE;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.STORED_BY;
import static com.crateo.storage.core.StorageTestFixtures.assertValidationFailure;
import static com.crateo.storage.core.StorageTestFixtures.png;
import static com.crateo.storage.core.StorageTestFixtures.storeCommand;
import static com.crateo.storage.core.constant.FileConstants.FIELD_SHA256;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoreFileFingerprint}: built from a command's parts and its content's digest, never the
 * content.
 */
class StoreFileFingerprintTest {

    private static final String SHA256_HEX = "ab";

    /**
     * Verifies {@code of} copies the command's business, purpose and user, and the digest in hex.
     */
    @Test
    void ofTakesTheCommandsPartsAndDigest() {
        StoreFileCommand command = storeCommand(png(LOGO_SIDE, LOGO_SIDE));
        byte[] sha256 = Sha256.digest(command.content());

        StoreFileFingerprint fingerprint = StoreFileFingerprint.of(command, sha256);

        assertThat(fingerprint).isEqualTo(
                new StoreFileFingerprint(BUSINESS_ID, PURPOSE, STORED_BY, HexFormat.of().formatHex(sha256)));
    }

    /**
     * Verifies each {@code null} component, and a blank digest, are rejected.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidComponents() {
        assertValidationFailure(() -> new StoreFileFingerprint(null, PURPOSE, STORED_BY, SHA256_HEX),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new StoreFileFingerprint(BUSINESS_ID, null, STORED_BY, SHA256_HEX),
                String.format(MSG_REQUIRED, FIELD_PURPOSE));
        assertValidationFailure(() -> new StoreFileFingerprint(BUSINESS_ID, PURPOSE, null, SHA256_HEX),
                String.format(MSG_REQUIRED, FIELD_STORED_BY));
        assertValidationFailure(() -> new StoreFileFingerprint(BUSINESS_ID, PURPOSE, STORED_BY, BLANK),
                String.format(MSG_BLANK, FIELD_SHA256));
    }
}
