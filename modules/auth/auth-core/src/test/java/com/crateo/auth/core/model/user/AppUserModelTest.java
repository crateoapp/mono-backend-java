package com.crateo.auth.core.model.user;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.appUser;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.user.UserConstants.APP_USER_MODEL_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code AppUserModel}: its text form never contains the password hash or personal data, whether the
 * email is verified, and the identity it carries.
 */
class AppUserModelTest {

    /**
     * Verifies {@code toString} shows the ID and authorization version and leaves out the hash, names and email.
     */
    @Test
    void toStringMasksPasswordHash() {
        UUID id = Ids.newId();
        AppUserModel user = appUser(id, null);

        assertThat(user.toString())
                .isEqualTo(String.format(APP_USER_MODEL_TO_STRING_FORMAT, id, AUTH_VERSION))
                .doesNotContain(PASSWORD_HASH, FIRST_NAME, LAST_NAME, EMAIL);
    }

    /**
     * Verifies {@code emailVerified} is true only once {@code emailVerifiedAt} is set.
     */
    @Test
    void emailVerifiedOnceDated() {
        UUID id = Ids.newId();

        assertThat(appUser(id, null).emailVerified()).isFalse();
        assertThat(appUser(id, NOW).emailVerified()).isTrue();
    }

    /**
     * Verifies {@code identity} carries the names, other names and email.
     */
    @Test
    void identityCarriesNamesAndEmail() {
        AppUserModel user = new AppUserModel(Ids.newId(), PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, LAST_NAME,
                OTHER_NAMES, EMAIL, null);

        assertThat(appUser(Ids.newId(), null).identity()).isEqualTo(identity());
        assertThat(user.identity()).isEqualTo(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL));
    }
}
