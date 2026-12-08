package com.crateo.platform.contracts.idempotency;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.MAX_IDEMPOTENCY_KEY_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code IdempotencyKey}: allowed characters, the length limit, and keys derived from a UUID.
 */
class IdempotencyKeyTest {

    private static final String KEY_CHARACTER = "a";

    /**
     * Verifies keys made of letters, digits, {@code .}, {@code _}, {@code :} and {@code -} are accepted unchanged.
     *
     * @param value the key text
     */
    @ParameterizedTest
    @ValueSource(strings = {"order-123", "loc-1:prod-2", "A.b_C:d-9", "0190b1f2-7c3a-7000-8000-000000000001"})
    void acceptsAllowedCharacters(String value) {
        IdempotencyKey key = IdempotencyKey.of(value);

        assertThat(key.value()).isEqualTo(value);
        assertThat(key).hasToString(value).isEqualTo(IdempotencyKey.of(value));
    }

    /**
     * Verifies a key exactly {@code MAX_IDEMPOTENCY_KEY_LENGTH} long is accepted.
     */
    @Test
    void acceptsMaximumLength() {
        String value = KEY_CHARACTER.repeat(MAX_IDEMPOTENCY_KEY_LENGTH);

        assertThat(IdempotencyKey.of(value).value()).hasSize(MAX_IDEMPOTENCY_KEY_LENGTH);
    }

    /**
     * Verifies a key one character over {@code MAX_IDEMPOTENCY_KEY_LENGTH} is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsOverMaximumLength() {
        int length = MAX_IDEMPOTENCY_KEY_LENGTH + 1;
        String value = KEY_CHARACTER.repeat(length);

        assertValidationFailure(() -> IdempotencyKey.of(value),
                String.format(MSG_MAX_LENGTH, FIELD_IDEMPOTENCY_KEY, MAX_IDEMPOTENCY_KEY_LENGTH, length));
    }

    /**
     * Verifies {@code null}, empty and whitespace-only keys are rejected with {@code MSG_BLANK}.
     *
     * @param value the blank key
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsBlank(String value) {
        assertValidationFailure(() -> IdempotencyKey.of(value), String.format(MSG_BLANK, FIELD_IDEMPOTENCY_KEY));
    }

    /**
     * Verifies keys with other characters (spaces, slashes, non-ASCII) are rejected with {@code MSG_INVALID_FORMAT}.
     *
     * @param value the invalid key
     */
    @ParameterizedTest
    @ValueSource(strings = {"order 123", "a/b", "naïra", "key\n", "a;b"})
    void rejectsDisallowedCharacters(String value) {
        assertValidationFailure(() -> IdempotencyKey.of(value), String.format(MSG_INVALID_FORMAT, FIELD_IDEMPOTENCY_KEY));
    }

    /**
     * Verifies {@code of(UUID)} uses the UUID's canonical text.
     */
    @Test
    void ofUuidUsesCanonicalText() {
        UUID id = Ids.newId();

        assertThat(IdempotencyKey.of(id).value()).isEqualTo(id.toString());
    }

    /**
     * Verifies {@code of(UUID)} rejects {@code null} with {@code MSG_REQUIRED}.
     */
    @Test
    void ofUuidRejectsNull() {
        assertValidationFailure(() -> IdempotencyKey.of((UUID) null), String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
    }
}
