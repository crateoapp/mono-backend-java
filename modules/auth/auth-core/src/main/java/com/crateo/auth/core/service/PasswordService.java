package com.crateo.auth.core.service;

import static com.crateo.auth.core.constant.PasswordConstants.MAX_PASSWORD_LENGTH;

import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;

/**
 * Hashes and checks passwords with Argon2id ({@code AuthConfiguration.passwordEncoder}). Each hash takes
 * {@code crateo.auth.password.memory-kib} of memory, so only {@code max-concurrent} run at once (one per CPU core by
 * default, as Keycloak does); a caller that can't get a slot within {@code max-wait} gets {@code AUTH_SIGN_IN_BUSY}
 * instead of piling up memory.
 *
 * <p>{@code matchDummy} lets a sign-in for an unknown email spend the same time as one with a wrong password, so the
 * response time never reveals whether an account exists.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface PasswordService {

    /**
     * Hashes {@code password} for storage.
     *
     * @param password the password
     * @return the hash, prefixed {@code {argon2}}
     * @throws CrateoException with {@code AUTH_SIGN_IN_BUSY} when no hashing slot frees up in time, or
     *                         {@code COMMON_VALIDATION_FAILED} when {@code password} is blank or longer than
     *                         {@code MAX_PASSWORD_LENGTH}
     */
    String hash(@NotBlank @Size(max = MAX_PASSWORD_LENGTH) String password);

    /**
     * Checks {@code password} against a stored hash.
     *
     * @param password     the password as typed
     * @param passwordHash the stored hash
     * @return {@code true} when they match
     * @throws CrateoException with {@code AUTH_SIGN_IN_BUSY} when no hashing slot frees up in time, or
     *                         {@code COMMON_VALIDATION_FAILED} when an argument is blank or {@code password} is
     *                         longer than {@code MAX_PASSWORD_LENGTH}
     */
    boolean matches(@NotBlank @Size(max = MAX_PASSWORD_LENGTH) String password, @NotBlank String passwordHash);

    /**
     * Spends the time of one password check without a real hash, for an email that has no account.
     *
     * @param password the password as typed
     * @throws CrateoException with {@code AUTH_SIGN_IN_BUSY} when no hashing slot frees up in time, or
     *                         {@code COMMON_VALIDATION_FAILED} when {@code password} is blank or longer than
     *                         {@code MAX_PASSWORD_LENGTH}
     */
    void matchDummy(@NotBlank @Size(max = MAX_PASSWORD_LENGTH) String password);
}
