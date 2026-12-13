package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.constant.user.UserConstants.SESSION_USER_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.model.user.UserIdentity;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SessionUser}: the identity it carries and the {@code toString} that leaves out personal data.
 */
class SessionUserTest {

    private final SessionUser sessionUser = new SessionUser(AUTH_VERSION, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL);

    /**
     * Verifies {@code identity} carries the names, other names and email.
     */
    @Test
    void identityCarriesNamesAndEmail() {
        assertThat(sessionUser.identity()).isEqualTo(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL));
    }

    /**
     * Verifies {@code toString} shows only the authorization version.
     */
    @Test
    void toStringLeavesOutPersonalData() {
        assertThat(sessionUser.toString())
                .isEqualTo(String.format(SESSION_USER_TO_STRING_FORMAT, AUTH_VERSION))
                .doesNotContain(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL);
    }
}
