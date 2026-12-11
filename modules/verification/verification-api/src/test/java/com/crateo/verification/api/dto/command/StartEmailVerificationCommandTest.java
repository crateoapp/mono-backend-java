package com.crateo.verification.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_FIRST_NAME;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.START_EMAIL_VERIFICATION_COMMAND_TO_STRING_FORMAT;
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
 * Unit tests for {@code StartEmailVerificationCommand}: required components, the email's shape and length, the first
 * name's length, and the {@code toString} that hides the personal data.
 */
class StartEmailVerificationCommandTest {

    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final UUID USER_ID = Ids.newId();
    private static final String EMAIL = "ada@example.com";
    private static final String FIRST_NAME = "Ada";
    private static final String DOMAIN = "@example.com";
    private static final String LOCAL_PART_CHARACTER = "a";
    private static final String NAME_CHARACTER = "n";

    /**
     * Verifies a valid command keeps every component as given.
     */
    @Test
    void keepsComponents() {
        StartEmailVerificationCommand command = new StartEmailVerificationCommand(KEY, USER_ID, EMAIL, FIRST_NAME);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.userId()).isEqualTo(USER_ID);
        assertThat(command.email()).isEqualTo(EMAIL);
        assertThat(command.firstName()).isEqualTo(FIRST_NAME);
    }

    /**
     * Verifies a {@code null} key or user is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new StartEmailVerificationCommand(null, USER_ID, EMAIL, FIRST_NAME),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new StartEmailVerificationCommand(KEY, null, EMAIL, FIRST_NAME),
                String.format(MSG_REQUIRED, FIELD_USER_ID));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only email is rejected with {@code MSG_BLANK}.
     *
     * @param email the blank email
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankEmail(String email) {
        assertValidationFailure(() -> new StartEmailVerificationCommand(KEY, USER_ID, email, FIRST_NAME),
                String.format(MSG_BLANK, FIELD_EMAIL));
    }

    /**
     * Verifies an email not shaped like an address is rejected with {@code MSG_INVALID_FORMAT}.
     *
     * @param email the malformed email
     */
    @ParameterizedTest
    @ValueSource(strings = {"ada", "ada@example", "ada@@example.com", "ada @example.com", "@example.com"})
    void rejectsMalformedEmail(String email) {
        assertValidationFailure(() -> new StartEmailVerificationCommand(KEY, USER_ID, email, FIRST_NAME),
                String.format(MSG_INVALID_FORMAT, FIELD_EMAIL));
    }

    /**
     * Verifies an email exactly {@code MAX_EMAIL_LENGTH} long is accepted, and one character more is rejected with
     * {@code MSG_MAX_LENGTH}.
     */
    @Test
    void limitsEmailLength() {
        int over = MAX_EMAIL_LENGTH + 1;
        String longest = emailOfLength(MAX_EMAIL_LENGTH);
        String tooLong = emailOfLength(over);

        assertThat(new StartEmailVerificationCommand(KEY, USER_ID, longest, FIRST_NAME).email()).isEqualTo(longest);
        assertValidationFailure(() -> new StartEmailVerificationCommand(KEY, USER_ID, tooLong, FIRST_NAME),
                String.format(MSG_MAX_LENGTH, FIELD_EMAIL, MAX_EMAIL_LENGTH, over));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only first name is rejected with {@code MSG_BLANK}.
     *
     * @param firstName the blank first name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankFirstName(String firstName) {
        assertValidationFailure(() -> new StartEmailVerificationCommand(KEY, USER_ID, EMAIL, firstName),
                String.format(MSG_BLANK, FIELD_FIRST_NAME));
    }

    /**
     * Verifies a first name exactly {@code MAX_FIRST_NAME_LENGTH} long is accepted, and one character more is
     * rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void limitsFirstNameLength() {
        int over = MAX_FIRST_NAME_LENGTH + 1;
        String longest = NAME_CHARACTER.repeat(MAX_FIRST_NAME_LENGTH);
        String tooLong = NAME_CHARACTER.repeat(over);

        assertThat(new StartEmailVerificationCommand(KEY, USER_ID, EMAIL, longest).firstName()).isEqualTo(longest);
        assertValidationFailure(() -> new StartEmailVerificationCommand(KEY, USER_ID, EMAIL, tooLong),
                String.format(MSG_MAX_LENGTH, FIELD_FIRST_NAME, MAX_FIRST_NAME_LENGTH, over));
    }

    /**
     * Verifies {@code toString} shows the key and user only, never the email or the name.
     */
    @Test
    void toStringHidesPersonalData() {
        StartEmailVerificationCommand command = new StartEmailVerificationCommand(KEY, USER_ID, EMAIL, FIRST_NAME);

        assertThat(command).hasToString(String.format(START_EMAIL_VERIFICATION_COMMAND_TO_STRING_FORMAT, KEY,
                USER_ID));
        assertThat(command.toString()).doesNotContain(EMAIL, FIRST_NAME);
    }

    /**
     * Builds a valid address {@code length} characters long.
     *
     * @param length the total length
     * @return the address
     */
    private static String emailOfLength(int length) {
        return LOCAL_PART_CHARACTER.repeat(length - DOMAIN.length()) + DOMAIN;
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
