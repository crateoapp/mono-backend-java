package com.crateo.auth.core.service;

import com.crateo.auth.core.model.AppUserModel;
import com.crateo.auth.core.model.SignInResult.EmailVerificationRequired;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import org.springframework.validation.annotation.Validated;

/**
 * Sends unverified users a new email-verification link: when they ask on the "check your inbox" screen, and after
 * they sign in with the right password. Both wait for one cooldown per email
 * ({@code crateo.auth.email-verification.resend-cooldown}), which the sign-up's first email restarts, so nothing
 * can flood an inbox. A new link replaces every
 * earlier one. No link is sent while the user's sign-up is still open: its saga sends the first one, which a new link
 * would cancel. The email itself is sent in the background ({@code VerificationEmailSender}). Every outcome is
 * written to the security audit log.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface VerificationResendService {

    /**
     * Sends {@code user}, who just signed in with the right password but an unverified email, a new link unless the
     * email's cooldown is running or the sign-up is still open; then answers what the sign-in returns. Runs in the
     * system scope.
     *
     * @param user     the signed-in user, not yet verified
     * @param email    the user's normalised address
     * @param clientIp the caller's IP address
     * @return {@code emailSent} {@code true} when a link is on its way (sent now, or by the open sign-up), with when
     * the next one may be asked for
     * @throws ConstraintViolationException when an argument is null, blank or invalid
     */
    EmailVerificationRequired resendAfterSignIn(
            @NotNull @Valid AppUserModel user,
            @NotBlank String email,
            @NotBlank String clientIp
    );

    /**
     * Sends a new link to {@code email}'s user when asked: guard, the IP's request budget, the email's format; then
     * takes the email's cooldown slot, for every address alike; then sends when the user exists, is unverified, the
     * slot was free and the sign-up is not open. The answer is only when the slot frees up next, which every address
     * has alike, so it never tells whether an account exists. Call it with no {@code TenantContext} scope.
     *
     * @param email    the address as typed; trimmed and lower-cased before use
     * @param clientIp the caller's IP address
     * @return when the next verification email may be asked for
     * @throws ConstraintViolationException when an argument is blank
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} when the IP has no requests left, or
     *                                      {@code COMMON_VALIDATION_FAILED} when the email is malformed
     */
    Instant resend(@NotBlank String email, @NotBlank String clientIp);
}
