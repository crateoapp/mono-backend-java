package com.crateo.storage.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_PURPOSE;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.storage.api.StorageApiConstants.FIELD_CONTENT;
import static com.crateo.storage.api.StorageApiConstants.FIELD_STORED_BY;
import static com.crateo.storage.api.StorageApiConstants.MAX_FILE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.MIN_FILE_BYTES;
import static com.crateo.storage.api.StorageApiConstants.STORE_FILE_COMMAND_TO_STRING_FORMAT;
import static com.crateo.storage.api.StorageApiTestFixtures.BUSINESS_ID;
import static com.crateo.storage.api.StorageApiTestFixtures.CONTENT;
import static com.crateo.storage.api.StorageApiTestFixtures.KEY;
import static com.crateo.storage.api.StorageApiTestFixtures.STORED_BY;
import static com.crateo.storage.api.StorageApiTestFixtures.assertValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.storage.api.enums.FilePurpose;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code StoreFileCommand}: required components, the content's size bounds, equality by the content's
 * bytes, and a {@code toString} that shows the size, never the bytes.
 */
class StoreFileCommandTest {

    private static final FilePurpose PURPOSE = FilePurpose.BUSINESS_LOGO;
    private static final byte[] NO_BYTES = {};
    private static final byte[] OTHER_CONTENT = {9, 9, 9};

    /**
     * Verifies a valid command keeps every component as given.
     */
    @Test
    void keepsComponents() {
        StoreFileCommand command = command(CONTENT);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(command.purpose()).isEqualTo(PURPOSE);
        assertThat(command.storedBy()).isEqualTo(STORED_BY);
        assertThat(command.content()).isEqualTo(CONTENT);
    }

    /**
     * Verifies content of exactly {@code MIN_FILE_BYTES} and {@code MAX_FILE_BYTES} is accepted.
     */
    @Test
    void acceptsContentAtItsBounds() {
        assertThat(command(new byte[MIN_FILE_BYTES]).content()).hasSize(MIN_FILE_BYTES);
        assertThat(command(new byte[MAX_FILE_BYTES]).content()).hasSize(MAX_FILE_BYTES);
    }

    /**
     * Verifies empty content, and content one byte over {@code MAX_FILE_BYTES}, are rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void rejectsContentOutsideItsBounds() {
        int tooLarge = MAX_FILE_BYTES + 1;

        assertValidationFailure(() -> command(NO_BYTES),
                String.format(MSG_BETWEEN, FIELD_CONTENT, MIN_FILE_BYTES, MAX_FILE_BYTES, NO_BYTES.length));
        assertValidationFailure(() -> command(new byte[tooLarge]),
                String.format(MSG_BETWEEN, FIELD_CONTENT, MIN_FILE_BYTES, MAX_FILE_BYTES, tooLarge));
    }

    /**
     * Verifies each {@code null} component is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new StoreFileCommand(null, BUSINESS_ID, PURPOSE, STORED_BY, CONTENT),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new StoreFileCommand(KEY, null, PURPOSE, STORED_BY, CONTENT),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new StoreFileCommand(KEY, BUSINESS_ID, null, STORED_BY, CONTENT),
                String.format(MSG_REQUIRED, FIELD_PURPOSE));
        assertValidationFailure(() -> new StoreFileCommand(KEY, BUSINESS_ID, PURPOSE, null, CONTENT),
                String.format(MSG_REQUIRED, FIELD_STORED_BY));
        assertValidationFailure(() -> new StoreFileCommand(KEY, BUSINESS_ID, PURPOSE, STORED_BY, null),
                String.format(MSG_REQUIRED, FIELD_CONTENT));
    }

    /**
     * Verifies two commands with equal components and equal content bytes, in different arrays, are equal and hash
     * alike, and that the command equals itself.
     */
    @Test
    void equalsByContentBytes() {
        StoreFileCommand command = command(CONTENT);
        StoreFileCommand same = command(CONTENT.clone());

        assertThat(command).isEqualTo(command).isEqualTo(same).hasSameHashCodeAs(same);
    }

    /**
     * Verifies a command differs from one with any other component, and from anything that is not a command.
     */
    @Test
    void differsByEveryComponent() {
        StoreFileCommand command = command(CONTENT);

        assertThat(command)
                .isNotEqualTo(new StoreFileCommand(IdempotencyKey.of(Ids.newId()), BUSINESS_ID, PURPOSE, STORED_BY,
                        CONTENT))
                .isNotEqualTo(new StoreFileCommand(KEY, Ids.newId(), PURPOSE, STORED_BY, CONTENT))
                .isNotEqualTo(new StoreFileCommand(KEY, BUSINESS_ID, PURPOSE, Ids.newId(), CONTENT))
                .isNotEqualTo(command(OTHER_CONTENT))
                .isNotEqualTo(new Object());
    }

    /**
     * Verifies {@code toString} shows the content's size and never its bytes.
     */
    @Test
    void toStringShowsTheSizeOnly() {
        assertThat(command(CONTENT)).hasToString(String.format(STORE_FILE_COMMAND_TO_STRING_FORMAT, KEY, BUSINESS_ID,
                PURPOSE, STORED_BY, CONTENT.length));
    }

    /**
     * Builds a command with {@code content}, every other component valid.
     *
     * @param content the file's bytes
     * @return the command
     */
    private static StoreFileCommand command(byte[] content) {
        return new StoreFileCommand(KEY, BUSINESS_ID, PURPOSE, STORED_BY, content);
    }
}
