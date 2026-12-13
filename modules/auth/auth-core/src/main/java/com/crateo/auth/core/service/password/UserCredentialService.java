package com.crateo.auth.core.service.password;

import com.crateo.auth.core.model.password.PasswordChange;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Changes a user's sign-in credentials in {@code crateo_auth}, in one short transaction with no network call inside.
 * What must happen after the commit (Redis, rate limits, audit) is the caller's.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface UserCredentialService {

    /**
     * Sets {@code userId}'s password to {@code passwordHash} and signs the user out everywhere, in one transaction:
     * stores the hash, raises the authorization version by one (so access tokens issued before are refused once Redis
     * holds it), marks the email verified unless it already was (the reset link proved the user owns it), and revokes
     * every refresh token of the user in every business. Call it in the system scope, which the revocation across
     * businesses needs.
     *
     * @param userId       the user
     * @param passwordHash the hash from {@code PasswordEncoderService.hash}, never the password itself
     * @return the user's email and new authorization version, for the steps after the commit
     * @throws ConstraintViolationException when {@code userId} is null or {@code passwordHash} blank
     * @throws IllegalStateException        when the user has no account, which a valid link never names
     */
    PasswordChange changePassword(@NotNull UUID userId, @NotBlank String passwordHash);
}
