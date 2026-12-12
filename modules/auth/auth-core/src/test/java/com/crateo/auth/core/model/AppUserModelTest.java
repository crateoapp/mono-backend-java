package com.crateo.auth.core.model;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.constant.UserConstants.APP_USER_MODEL_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code AppUserModel}: its text form never contains the password hash, and whether the email is
 * verified.
 */
class AppUserModelTest {

    /**
     * Verifies {@code toString} shows the ID and authorization version and masks the hash.
     */
    @Test
    void toStringMasksPasswordHash() {
        UUID id = Ids.newId();
        AppUserModel user = new AppUserModel(id, PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, null);

        assertThat(user.toString())
                .isEqualTo(String.format(APP_USER_MODEL_TO_STRING_FORMAT, id, AUTH_VERSION))
                .doesNotContain(PASSWORD_HASH, FIRST_NAME);
    }

    /**
     * Verifies {@code emailVerified} is true only once {@code emailVerifiedAt} is set.
     */
    @Test
    void emailVerifiedOnceDated() {
        UUID id = Ids.newId();

        assertThat(new AppUserModel(id, PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, null).emailVerified()).isFalse();
        assertThat(new AppUserModel(id, PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, NOW).emailVerified()).isTrue();
    }
}
