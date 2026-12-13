package com.crateo.auth.core.service.password;

import static com.crateo.auth.core.constant.password.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.validation.annotation.Validated;

/**
 * Password reset by email: asking for a link, and setting a new password with it. Links share the per-email cooldown
 * of every account email, and every outcome is audited.
 */
@Validated
public interface PasswordResetService {

    /**
     * Checks the IP limit, takes the email's cooldown slot, and emails the account's owner a reset link when the slot
     * was free. The answer is the same whether or not the email has an account.
     *
     * @param email    the address as typed
     * @param clientIp the caller's IP address
     * @return when the next link may be asked for
     * @throws ConstraintViolationException when an argument is blank
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} or {@code COMMON_VALIDATION_FAILED}
     */
    Instant requestReset(@NotBlank String email, @NotBlank String clientIp);

    /**
     * Checks the IP limit, hashes {@code newPassword}, uses {@code token} (once only), then stores the hash and signs
     * the user out everywhere. Redis then refuses the user's older access tokens; a Redis failure is only logged.
     *
     * @param clientIp    the caller's IP address
     * @param token       the token from the link
     * @param newPassword the new password, already checked against the password rule
     * @throws ConstraintViolationException when an argument is blank or too long
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED}, {@code AUTH_SIGN_IN_BUSY} or
     *                                      {@code VERIFICATION_TOKEN_INVALID}
     */
    void confirmReset(
            @NotBlank String clientIp,
            @NotBlank @Size(max = MAX_TOKEN_LENGTH) String token,
            @NotBlank @Size(max = MAX_PASSWORD_LENGTH) String newPassword
    );
}
