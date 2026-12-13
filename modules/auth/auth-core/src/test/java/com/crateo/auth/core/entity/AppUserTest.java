package com.crateo.auth.core.entity;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.user.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.id.Ids;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code AppUser}: a new user takes every part of its identity and starts with the email unverified,
 * missing parts are refused, and {@code markEmailVerified} sets the verified time.
 */
class AppUserTest {

    private static final String BLANK = " ";

    private final UUID id = Ids.newId();

    /**
     * Verifies a new user keeps its identity and hash, with the email unverified.
     */
    @Test
    void takesIdentityWithEmailUnverified() {
        AppUser appUser = new AppUser(id, NOW, new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL),
                PASSWORD_HASH);

        assertThat(appUser.getId()).isEqualTo(id);
        assertThat(appUser.getEmail()).isEqualTo(EMAIL);
        assertThat(appUser.getFirstName()).isEqualTo(FIRST_NAME);
        assertThat(appUser.getLastName()).isEqualTo(LAST_NAME);
        assertThat(appUser.getOtherNames()).isEqualTo(OTHER_NAMES);
        assertThat(appUser.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        assertThat(appUser.getEmailVerifiedAt()).isNull();
        assertThat(appUser.getCreatedAt()).isEqualTo(NOW);
        assertThat(appUser.getUpdatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code markEmailVerified} sets the verified and updated times, keeping the created time.
     */
    @Test
    void marksEmailVerified() {
        AppUser appUser = new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH);
        Instant verifiedAt = NOW.plusSeconds(1);

        appUser.markEmailVerified(verifiedAt);

        assertThat(appUser.getEmailVerifiedAt()).isEqualTo(verifiedAt);
        assertThat(appUser.getUpdatedAt()).isEqualTo(verifiedAt);
        assertThat(appUser.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code markEmailVerified} without a time is refused, leaving the email unverified.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesVerifyWithoutTime() {
        AppUser appUser = new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH);

        assertValidationFailure(() -> appUser.markEmailVerified(null), String.format(MSG_REQUIRED, FIELD_NOW));
        assertThat(appUser.getEmailVerifiedAt()).isNull();
    }

    /**
     * Verifies a missing ID, time or identity, and a blank password hash, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new AppUser(null, NOW, identity(EMAIL), PASSWORD_HASH),
                String.format(MSG_REQUIRED, FIELD_ID));
        assertValidationFailure(() -> new AppUser(id, null, identity(EMAIL), PASSWORD_HASH),
                String.format(MSG_REQUIRED, FIELD_NOW));
        assertValidationFailure(() -> new AppUser(id, NOW, null, PASSWORD_HASH),
                String.format(MSG_REQUIRED, FIELD_IDENTITY));
        assertValidationFailure(() -> new AppUser(id, NOW, identity(EMAIL), BLANK),
                String.format(MSG_BLANK, FIELD_PASSWORD_HASH));
    }
}
