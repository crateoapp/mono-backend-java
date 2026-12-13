package com.crateo.auth.core.service.impl.password;

import static com.crateo.auth.core.constant.password.PasswordResetConstants.MSG_RESET_USER_MISSING;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.model.password.PasswordChange;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.password.UserCredentialService;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code UserCredentialService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class UserCredentialServiceImpl implements UserCredentialService {

    private static final Logger log = LoggerFactory.getLogger(UserCredentialServiceImpl.class);

    private final Clock clock;
    private final AppUserRepo appUserRepo;
    private final RefreshTokenRepo refreshTokenRepo;

    /**
     * Creates the service.
     *
     * @param clock            the clock that dates the change and the revocation
     * @param appUserRepo      stores the new password and reads the result
     * @param refreshTokenRepo revokes the user's refresh tokens
     */
    public UserCredentialServiceImpl(Clock clock, AppUserRepo appUserRepo, RefreshTokenRepo refreshTokenRepo) {
        this.clock = clock;
        this.appUserRepo = appUserRepo;
        this.refreshTokenRepo = refreshTokenRepo;
    }

    @Override
    @AuthTransactional
    public PasswordChange changePassword(UUID userId, String passwordHash) {
        Instant now = clock.instant();
        appUserRepo.changePassword(now, userId, passwordHash);
        PasswordChange change = appUserRepo.findPasswordChangeById(userId)
                .orElseThrow(() -> new IllegalStateException(String.format(MSG_RESET_USER_MISSING, userId)));
        int revoked = refreshTokenRepo.revokeAllOfUser(userId, now);
        log.info("Changed the password of user {} (now at authorization version {}) and revoked {} refresh tokens",
                userId, change.authVersion(), revoked);
        return change;
    }
}
