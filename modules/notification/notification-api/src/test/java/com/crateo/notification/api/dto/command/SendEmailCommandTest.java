package com.crateo.notification.api.dto.command;

import static com.crateo.notification.api.NotificationApiConstants.FIELD_PARAMS;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_RECIPIENT;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_TEMPLATE;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_BUSINESS_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITER_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITE_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_RESET_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_SIGN_IN_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.notification.api.NotificationApiConstants.SEND_EMAIL_COMMAND_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.HashMap;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code SendEmailCommand}: required components, the recipient's shape and length, the template's
 * required parameters, the defensive copy of {@code params} and the masked {@code toString}.
 */
class SendEmailCommandTest {

    private static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    private static final EmailTemplate TEMPLATE = EmailTemplate.EMAIL_VERIFICATION;
    private static final String RECIPIENT = "ada@example.com";
    private static final String FIRST_NAME = "Ada";
    private static final String VERIFICATION_URL = "https://app.crateo.test/verify?token=secret";
    private static final String EXTRA_PARAM = "extra";
    private static final String EXTRA_VALUE = "ignored";
    private static final String DOMAIN = "@example.com";
    private static final String LOCAL_PART_CHARACTER = "a";
    private static final Map<String, String> PARAMS =
            Map.of(PARAM_FIRST_NAME, FIRST_NAME, PARAM_VERIFICATION_URL, VERIFICATION_URL);

    /**
     * Verifies a valid command keeps every component as given.
     */
    @Test
    void keepsComponents() {
        SendEmailCommand command = new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, PARAMS);

        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.template()).isEqualTo(TEMPLATE);
        assertThat(command.recipient()).isEqualTo(RECIPIENT);
        assertThat(command.params()).isEqualTo(PARAMS);
    }

    /**
     * Verifies {@code params} is copied: a later change to the caller's map does not reach the command, and the
     * command's map cannot be changed.
     */
    @Test
    void copiesParams() {
        Map<String, String> params = new HashMap<>(PARAMS);
        SendEmailCommand command = new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, params);

        params.put(EXTRA_PARAM, EXTRA_VALUE);

        Map<String, String> copied = command.params();

        assertThat(copied).isEqualTo(PARAMS);
        assertThatThrownBy(() -> copied.put(EXTRA_PARAM, EXTRA_VALUE))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies parameters the template does not need are accepted and kept.
     */
    @Test
    void acceptsExtraParams() {
        Map<String, String> params = new HashMap<>(PARAMS);
        params.put(EXTRA_PARAM, EXTRA_VALUE);

        assertThat(new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, params).params()).containsEntry(EXTRA_PARAM,
                EXTRA_VALUE);
    }

    /**
     * Verifies {@code EMAIL_VERIFICATION} needs the first name and the verification link.
     */
    @Test
    void emailVerificationNeedsFirstNameAndLink() {
        assertThat(TEMPLATE.requiredParams()).containsExactlyInAnyOrder(PARAM_FIRST_NAME, PARAM_VERIFICATION_URL);
    }

    /**
     * Verifies {@code EMAIL_VERIFICATION_ACCOUNT_EXISTS} needs the same first name and verification link as
     * {@code EMAIL_VERIFICATION}.
     */
    @Test
    void accountExistsVerificationNeedsFirstNameAndLink() {
        assertThat(EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS.requiredParams())
                .containsExactlyInAnyOrder(PARAM_FIRST_NAME, PARAM_VERIFICATION_URL);
    }

    /**
     * Verifies {@code PASSWORD_RESET} needs the first name and the reset link.
     */
    @Test
    void passwordResetNeedsFirstNameAndResetLink() {
        assertThat(EmailTemplate.PASSWORD_RESET.requiredParams())
                .containsExactlyInAnyOrder(PARAM_FIRST_NAME, PARAM_RESET_URL);
    }

    /**
     * Verifies {@code INVITE} needs the inviter's name, the business's name and the invite link.
     */
    @Test
    void inviteNeedsNamesAndInviteLink() {
        assertThat(EmailTemplate.INVITE.requiredParams())
                .containsExactlyInAnyOrder(PARAM_INVITER_NAME, PARAM_BUSINESS_NAME, PARAM_INVITE_URL);
    }

    /**
     * Verifies {@code ACCOUNT_EXISTS} needs the first name and the sign-in link.
     */
    @Test
    void accountExistsNeedsFirstNameAndSignInLink() {
        assertThat(EmailTemplate.ACCOUNT_EXISTS.requiredParams())
                .containsExactlyInAnyOrder(PARAM_FIRST_NAME, PARAM_SIGN_IN_URL);
    }

    /**
     * Verifies a {@code null} key, template or parameter map is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertValidationFailure(() -> new SendEmailCommand(null, TEMPLATE, RECIPIENT, PARAMS),
                String.format(MSG_REQUIRED, FIELD_IDEMPOTENCY_KEY));
        assertValidationFailure(() -> new SendEmailCommand(KEY, null, RECIPIENT, PARAMS),
                String.format(MSG_REQUIRED, FIELD_TEMPLATE));
        assertValidationFailure(() -> new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, null),
                String.format(MSG_REQUIRED, FIELD_PARAMS));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only recipient is rejected with {@code MSG_BLANK}.
     *
     * @param recipient the blank recipient
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankRecipient(String recipient) {
        assertValidationFailure(() -> new SendEmailCommand(KEY, TEMPLATE, recipient, PARAMS),
                String.format(MSG_BLANK, FIELD_RECIPIENT));
    }

    /**
     * Verifies a recipient not shaped like an email address is rejected with {@code MSG_INVALID_FORMAT}.
     *
     * @param recipient the malformed recipient
     */
    @ParameterizedTest
    @ValueSource(strings = {"ada", "ada@example", "ada@@example.com", "ada @example.com", "@example.com", "ada@.com"})
    void rejectsMalformedRecipient(String recipient) {
        assertValidationFailure(() -> new SendEmailCommand(KEY, TEMPLATE, recipient, PARAMS),
                String.format(MSG_INVALID_FORMAT, FIELD_RECIPIENT));
    }

    /**
     * Verifies a recipient exactly {@code MAX_EMAIL_LENGTH} long is accepted.
     */
    @Test
    void acceptsMaximumLengthRecipient() {
        String recipient = recipientOfLength(MAX_EMAIL_LENGTH);

        assertThat(new SendEmailCommand(KEY, TEMPLATE, recipient, PARAMS).recipient()).hasSize(MAX_EMAIL_LENGTH);
    }

    /**
     * Verifies a recipient one character over {@code MAX_EMAIL_LENGTH} is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsOverMaximumLengthRecipient() {
        int length = MAX_EMAIL_LENGTH + 1;
        String recipient = recipientOfLength(length);

        assertValidationFailure(() -> new SendEmailCommand(KEY, TEMPLATE, recipient, PARAMS),
                String.format(MSG_MAX_LENGTH, FIELD_RECIPIENT, MAX_EMAIL_LENGTH, length));
    }

    /**
     * Verifies a missing required parameter is rejected with {@code MSG_BLANK} naming the parameter.
     */
    @Test
    void rejectsMissingRequiredParam() {
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, FIRST_NAME);

        assertValidationFailure(() -> new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, params),
                String.format(MSG_BLANK, PARAM_VERIFICATION_URL));
    }

    /**
     * Verifies an empty or whitespace-only required parameter is rejected with {@code MSG_BLANK} naming it.
     *
     * @param firstName the blank first name
     */
    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejectsBlankRequiredParam(String firstName) {
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, firstName, PARAM_VERIFICATION_URL, VERIFICATION_URL);

        assertValidationFailure(() -> new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, params),
                String.format(MSG_BLANK, PARAM_FIRST_NAME));
    }

    /**
     * Verifies a {@code null} value in an optional parameter fails the copy with {@code NullPointerException}.
     */
    @Test
    void rejectsNullParamValue() {
        Map<String, String> params = new HashMap<>(PARAMS);
        params.put(EXTRA_PARAM, null);

        assertThatThrownBy(() -> new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, params))
                .isInstanceOf(NullPointerException.class);
    }

    /**
     * Verifies {@code toString} shows the key and template only, never the recipient or the parameters.
     */
    @Test
    void toStringHidesRecipientAndParams() {
        SendEmailCommand command = new SendEmailCommand(KEY, TEMPLATE, RECIPIENT, PARAMS);

        assertThat(command).hasToString(String.format(SEND_EMAIL_COMMAND_TO_STRING_FORMAT, KEY, TEMPLATE));
        assertThat(command.toString()).doesNotContain(RECIPIENT, FIRST_NAME, VERIFICATION_URL);
    }

    /**
     * Builds a valid address {@code length} characters long.
     *
     * @param length the total length
     * @return the address
     */
    private static String recipientOfLength(int length) {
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
