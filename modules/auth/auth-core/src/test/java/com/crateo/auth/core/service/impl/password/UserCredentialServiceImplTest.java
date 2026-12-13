package com.crateo.auth.core.service.impl.password;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.constant.password.PasswordResetConstants.MSG_RESET_USER_MISSING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.model.password.PasswordChange;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.platform.contracts.id.Ids;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Unit tests for {@code UserCredentialServiceImpl} with its repositories mocked: the password change, the read of its
 * result and the revocation, and a user with no account. The queries themselves are covered against MySQL.
 */
class UserCredentialServiceImplTest {

    private static final int ONE_ROW = 1;
    private static final int TWO_TOKENS = 2;
    private static final PasswordChange CHANGE = new PasswordChange(EMAIL, AUTH_VERSION + 1);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final RefreshTokenRepo refreshTokenRepo = mock(RefreshTokenRepo.class);
    private final UserCredentialServiceImpl userCredentialService =
            new UserCredentialServiceImpl(CLOCK, appUserRepo, refreshTokenRepo);

    private final UUID userId = Ids.newId();

    /**
     * Verifies the change stores the hash at the clock's time, reads back the email and new version, revokes every
     * refresh token of the user at the same time, and returns the read result.
     */
    @Test
    void changesPasswordAndRevokesTokens() {
        when(appUserRepo.changePassword(NOW, userId, PASSWORD_HASH)).thenReturn(ONE_ROW);
        when(appUserRepo.findPasswordChangeById(userId)).thenReturn(Optional.of(CHANGE));
        when(refreshTokenRepo.revokeAllOfUser(userId, NOW)).thenReturn(TWO_TOKENS);

        assertThat(userCredentialService.changePassword(userId, PASSWORD_HASH)).isEqualTo(CHANGE);

        InOrder order = inOrder(appUserRepo, refreshTokenRepo);
        order.verify(appUserRepo).changePassword(NOW, userId, PASSWORD_HASH);
        order.verify(appUserRepo).findPasswordChangeById(userId);
        order.verify(refreshTokenRepo).revokeAllOfUser(userId, NOW);
    }

    /**
     * Verifies a user with no account fails with {@code IllegalStateException} before any token is revoked.
     */
    @Test
    void missingUserFails() {
        when(appUserRepo.findPasswordChangeById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userCredentialService.changePassword(userId, PASSWORD_HASH))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_RESET_USER_MISSING, userId));
        verifyNoInteractions(refreshTokenRepo);
    }
}
