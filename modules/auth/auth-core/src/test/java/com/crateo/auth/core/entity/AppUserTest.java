package com.crateo.auth.core.entity;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.UserConstants.FIELD_IDENTITY;
import static com.crateo.auth.core.constant.UserConstants.FIELD_PASSWORD_HASH;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.model.UserIdentity;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code AppUser}'s constructor: a new user takes every part of its identity and starts with the email
 * unverified, and missing parts are refused.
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
