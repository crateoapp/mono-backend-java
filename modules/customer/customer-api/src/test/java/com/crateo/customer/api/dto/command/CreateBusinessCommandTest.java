package com.crateo.customer.api.dto.command;

import static com.crateo.customer.api.CustomerApiConstants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_CREATED_BY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code CreateBusinessCommand}'s checks: required components, the name's length and its two-word rule.
 */
class CreateBusinessCommandTest {

    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final UUID CREATED_BY = Ids.newId();
    private static final String NAME = "Okafor Distribution";
    private static final String NAME_CHARACTER = "a";
    private static final String SPACE = " ";

    /**
     * Verifies a valid command keeps every component as given; the name is trimmed only when stored.
     */
    @Test
    void keepsComponents() {
        String name = SPACE + NAME + SPACE;

        CreateBusinessCommand command = new CreateBusinessCommand(KEY, BUSINESS_ID, name, CREATED_BY);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(command.name()).isEqualTo(name);
        assertThat(command.createdBy()).isEqualTo(CREATED_BY);
    }

    /**
     * Verifies names of two or more space-separated words are accepted, with any number of spaces around them.
     *
     * @param name the name
     */
    @ParameterizedTest
    @ValueSource(strings = {"Okafor Distribution", "  Bisi & Sons  ", "A B", "Acme  Big   Ltd", "Acme 1"})
    void acceptsTwoOrMoreWords(String name) {
        assertThat(command(name).name()).isEqualTo(name);
    }

    /**
     * Verifies one-word names, and names whose words are separated by anything but spaces, are rejected with
     * {@code MSG_INVALID_FORMAT}.
     *
     * @param name the name
     */
    @ParameterizedTest
    @ValueSource(strings = {"Okafor", "Okafor   ", "  Okafor", "Acme\tLtd", "Acme\nLtd", "Acme Ltd\n", "Acme Ltd"})
    void rejectsFewerThanTwoSpaceSeparatedWords(String name) {
        assertValidationFailure(() -> command(name), String.format(MSG_INVALID_FORMAT, FIELD_NAME));
    }

    /**
     * Verifies {@code null}, empty and whitespace-only names are rejected with {@code MSG_BLANK}.
     *
     * @param name the blank name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankName(String name) {
        assertValidationFailure(() -> command(name), String.format(MSG_BLANK, FIELD_NAME));
    }

    /**
     * Verifies a two-word name exactly {@code MAX_BUSINESS_NAME_LENGTH} long is accepted.
     */
    @Test
    void acceptsMaximumLength() {
        assertThat(command(twoWordName(MAX_BUSINESS_NAME_LENGTH)).name()).hasSize(MAX_BUSINESS_NAME_LENGTH);
    }

    /**
     * Verifies a name one character over {@code MAX_BUSINESS_NAME_LENGTH} is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsOverMaximumLength() {
        int length = MAX_BUSINESS_NAME_LENGTH + 1;

        assertValidationFailure(() -> command(twoWordName(length)),
                String.format(MSG_MAX_LENGTH, FIELD_NAME, MAX_BUSINESS_NAME_LENGTH, length));
    }

    /**
     * Verifies a {@code null} key, business or creator is rejected with {@code MSG_REQUIRED} naming that component.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new CreateBusinessCommand(null, BUSINESS_ID, NAME, CREATED_BY),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new CreateBusinessCommand(KEY, null, NAME, CREATED_BY),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new CreateBusinessCommand(KEY, BUSINESS_ID, NAME, null),
                String.format(MSG_REQUIRED, FIELD_CREATED_BY));
    }

    /**
     * Builds a command named {@code name}, every other component valid.
     *
     * @param name the business name
     * @return the command
     */
    private static CreateBusinessCommand command(String name) {
        return new CreateBusinessCommand(KEY, BUSINESS_ID, name, CREATED_BY);
    }

    /**
     * Builds a two-word name {@code length} characters long.
     *
     * @param length the total length, spaces included
     * @return the name
     */
    private static String twoWordName(int length) {
        return NAME_CHARACTER + SPACE + NAME_CHARACTER.repeat(length - 2);
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    private static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
