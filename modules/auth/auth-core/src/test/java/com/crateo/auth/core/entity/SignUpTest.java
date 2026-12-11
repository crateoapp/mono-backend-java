package com.crateo.auth.core.entity;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.SignUpConstants.FIELD_BUSINESS_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SignUp}: a new sign-up starts at {@code USER_CREATED}, due at once and not yet attempted, and
 * its constructor refuses missing parts.
 */
class SignUpTest {

    private static final String BLANK = " ";
    private static final int NOT_ATTEMPTED = 0;

    private final UUID id = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();

    /**
     * Verifies a new sign-up keeps its IDs and name, starts at {@code USER_CREATED} with no attempt, and is due at its
     * creation time.
     */
    @Test
    void startsDueAndNotAttempted() {
        SignUp signUp = new SignUp(id, NOW, userId, businessId, BUSINESS_NAME);

        assertThat(signUp.getId()).isEqualTo(id);
        assertThat(signUp.getUserId()).isEqualTo(userId);
        assertThat(signUp.getBusinessId()).isEqualTo(businessId);
        assertThat(signUp.getBusinessName()).isEqualTo(BUSINESS_NAME);
        assertThat(signUp.getStatus()).isEqualTo(SignUpStatus.USER_CREATED);
        assertThat(signUp.getAttempts()).isEqualTo(NOT_ATTEMPTED);
        assertThat(signUp.getNextAttemptAt()).isEqualTo(NOW);
        assertThat(signUp.getCreatedAt()).isEqualTo(NOW);
        assertThat(signUp.getUpdatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies every missing ID or time, and a blank business name, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new SignUp(null, NOW, userId, businessId, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new SignUp(id, null, userId, businessId, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new SignUp(id, NOW, null, businessId, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_USER_ID));
        assertValidationFailure(() -> new SignUp(id, NOW, userId, null, BUSINESS_NAME),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new SignUp(id, NOW, userId, businessId, BLANK),
                String.format(MSG_BLANK, FIELD_BUSINESS_NAME));
    }
}
