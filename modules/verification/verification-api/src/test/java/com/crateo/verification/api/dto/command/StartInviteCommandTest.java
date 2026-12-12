package com.crateo.verification.api.dto.command;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_EMAIL;
import static com.crateo.platform.contracts.Constants.MAX_BUSINESS_NAME_LENGTH;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITER_NAME;
import static com.crateo.verification.api.VerificationApiConstants.FIELD_INVITE_ID;
import static com.crateo.verification.api.VerificationApiConstants.MAX_FIRST_NAME_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.START_INVITE_COMMAND_TO_STRING_FORMAT;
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
 * Unit tests for {@code StartInviteCommand}: required components, the email's shape and length, the names' lengths,
 * and the {@code toString} that hides the personal data.
 */
class StartInviteCommandTest {

    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final UUID INVITE_ID = Ids.newId();
    private static final String EMAIL = "ada@example.com";
    private static final String INVITER_NAME = "Grace";
    private static final String BUSINESS_NAME = "Ada Stores";
    private static final String DOMAIN = "@example.com";
    private static final String LOCAL_PART_CHARACTER = "a";
    private static final String NAME_CHARACTER = "n";

    /**
     * Verifies a valid command keeps every component as given.
     */
    @Test
    void keepsComponents() {
        StartInviteCommand command = new StartInviteCommand(KEY, INVITE_ID, EMAIL, INVITER_NAME, BUSINESS_NAME);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.inviteId()).isEqualTo(INVITE_ID);
        assertThat(command.email()).isEqualTo(EMAIL);
        assertThat(command.inviterName()).isEqualTo(INVITER_NAME);
        assertThat(command.businessName()).isEqualTo(BUSINESS_NAME);
    }

    /**
     * Verifies a {@code null} key or invite is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new StartInviteCommand(null, INVITE_ID, EMAIL, INVITER_NAME, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new StartInviteCommand(KEY, null, EMAIL, INVITER_NAME, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_INVITE_ID));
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
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, email, INVITER_NAME, BUSINESS_NAME),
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
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, email, INVITER_NAME, BUSINESS_NAME),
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

        assertThat(new StartInviteCommand(KEY, INVITE_ID, longest, INVITER_NAME, BUSINESS_NAME).email())
                .isEqualTo(longest);
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, tooLong, INVITER_NAME, BUSINESS_NAME),
                String.format(MSG_MAX_LENGTH, FIELD_EMAIL, MAX_EMAIL_LENGTH, over));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only inviter name is rejected with {@code MSG_BLANK}.
     *
     * @param inviterName the blank inviter name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankInviterName(String inviterName) {
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, EMAIL, inviterName, BUSINESS_NAME),
                String.format(MSG_BLANK, FIELD_INVITER_NAME));
    }

    /**
     * Verifies an inviter name exactly {@code MAX_FIRST_NAME_LENGTH} long is accepted, and one character more is
     * rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void limitsInviterNameLength() {
        int over = MAX_FIRST_NAME_LENGTH + 1;
        String longest = NAME_CHARACTER.repeat(MAX_FIRST_NAME_LENGTH);
        String tooLong = NAME_CHARACTER.repeat(over);

        assertThat(new StartInviteCommand(KEY, INVITE_ID, EMAIL, longest, BUSINESS_NAME).inviterName())
                .isEqualTo(longest);
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, EMAIL, tooLong, BUSINESS_NAME),
                String.format(MSG_MAX_LENGTH, FIELD_INVITER_NAME, MAX_FIRST_NAME_LENGTH, over));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only business name is rejected with {@code MSG_BLANK}.
     *
     * @param businessName the blank business name
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankBusinessName(String businessName) {
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, EMAIL, INVITER_NAME, businessName),
                String.format(MSG_BLANK, FIELD_BUSINESS_NAME));
    }

    /**
     * Verifies a business name exactly {@code MAX_BUSINESS_NAME_LENGTH} long is accepted, and one character more is
     * rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void limitsBusinessNameLength() {
        int over = MAX_BUSINESS_NAME_LENGTH + 1;
        String longest = NAME_CHARACTER.repeat(MAX_BUSINESS_NAME_LENGTH);
        String tooLong = NAME_CHARACTER.repeat(over);

        assertThat(new StartInviteCommand(KEY, INVITE_ID, EMAIL, INVITER_NAME, longest).businessName())
                .isEqualTo(longest);
        assertValidationFailure(() -> new StartInviteCommand(KEY, INVITE_ID, EMAIL, INVITER_NAME, tooLong),
                String.format(MSG_MAX_LENGTH, FIELD_BUSINESS_NAME, MAX_BUSINESS_NAME_LENGTH, over));
    }

    /**
     * Verifies {@code toString} shows the key and invite only, never the email or the names.
     */
    @Test
    void toStringHidesPersonalData() {
        StartInviteCommand command = new StartInviteCommand(KEY, INVITE_ID, EMAIL, INVITER_NAME, BUSINESS_NAME);

        assertThat(command).hasToString(String.format(START_INVITE_COMMAND_TO_STRING_FORMAT, KEY, INVITE_ID));
        assertThat(command.toString()).doesNotContain(EMAIL, INVITER_NAME, BUSINESS_NAME);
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
