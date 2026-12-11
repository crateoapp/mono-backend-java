package com.crateo.notification.core.entity;

import static com.crateo.notification.api.NotificationApiConstants.FIELD_PARAMS;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_RECIPIENT;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_TEMPLATE;
import static com.crateo.notification.core.NotificationTestFixtures.NOW;
import static com.crateo.notification.core.NotificationTestFixtures.RECIPIENT;
import static com.crateo.notification.core.NotificationTestFixtures.TEMPLATE;
import static com.crateo.notification.core.NotificationTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_MAX_LENGTH;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.notification.core.enums.EmailDeliveryStatus;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for the {@code EmailDelivery} entity: the {@code PENDING} state the constructor creates and the
 * arguments it refuses.
 */
class EmailDeliveryTest {

    private static final UUID ID = Ids.newId();
    private static final String PARAMS_JSON = "{\"firstName\":\"Ada\"}";
    private static final String RECIPIENT_CHARACTER = "a";
    private static final int NO_ATTEMPTS = 0;

    /**
     * Verifies a new delivery holds what it is given and starts {@code PENDING}, due at once, with no attempts, no
     * error and no send time.
     */
    @Test
    void startsPendingAndDue() {
        EmailDelivery emailDelivery = new EmailDelivery(ID, NOW, PARAMS_JSON, TEMPLATE, RECIPIENT);

        assertThat(emailDelivery.getId()).isEqualTo(ID);
        assertThat(emailDelivery.getTemplate()).isEqualTo(TEMPLATE);
        assertThat(emailDelivery.getRecipient()).isEqualTo(RECIPIENT);
        assertThat(emailDelivery.getParams()).isEqualTo(PARAMS_JSON);
        assertThat(emailDelivery.getStatus()).isEqualTo(EmailDeliveryStatus.PENDING);
        assertThat(emailDelivery.getAttempts()).isEqualTo(NO_ATTEMPTS);
        assertThat(emailDelivery.getNextAttemptAt()).isEqualTo(NOW);
        assertThat(emailDelivery.getLastError()).isNull();
        assertThat(emailDelivery.getSentAt()).isNull();
        assertThat(emailDelivery.getCreatedAt()).isEqualTo(NOW);
        assertThat(emailDelivery.getUpdatedAt()).isEqualTo(NOW);
        assertThat(emailDelivery.isNew()).isTrue();
    }

    /**
     * Verifies a {@code null} ID, time or template is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullArguments() {
        assertValidationFailure(() -> new EmailDelivery(null, NOW, PARAMS_JSON, TEMPLATE, RECIPIENT),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new EmailDelivery(ID, null, PARAMS_JSON, TEMPLATE, RECIPIENT),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new EmailDelivery(ID, NOW, PARAMS_JSON, null, RECIPIENT),
                String.format(MSG_REQUIRED, FIELD_TEMPLATE));
    }

    /**
     * Verifies {@code null}, empty or whitespace-only parameters are rejected with {@code MSG_BLANK}.
     *
     * @param params the blank parameters
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void rejectsBlankParams(String params) {
        assertValidationFailure(() -> new EmailDelivery(ID, NOW, params, TEMPLATE, RECIPIENT),
                String.format(MSG_BLANK, FIELD_PARAMS));
    }

    /**
     * Verifies a {@code null}, empty or whitespace-only recipient is rejected with {@code MSG_BLANK}.
     *
     * @param recipient the blank recipient
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void rejectsBlankRecipient(String recipient) {
        assertValidationFailure(() -> new EmailDelivery(ID, NOW, PARAMS_JSON, TEMPLATE, recipient),
                String.format(MSG_BLANK, FIELD_RECIPIENT));
    }

    /**
     * Verifies a recipient one character over {@code MAX_EMAIL_LENGTH} is rejected with {@code MSG_MAX_LENGTH}.
     */
    @Test
    void rejectsOverMaximumLengthRecipient() {
        int length = MAX_EMAIL_LENGTH + 1;
        String recipient = RECIPIENT_CHARACTER.repeat(length);

        assertValidationFailure(() -> new EmailDelivery(ID, NOW, PARAMS_JSON, TEMPLATE, recipient),
                String.format(MSG_MAX_LENGTH, FIELD_RECIPIENT, MAX_EMAIL_LENGTH, length));
    }
}
