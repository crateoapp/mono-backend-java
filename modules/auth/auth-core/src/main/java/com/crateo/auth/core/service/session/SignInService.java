package com.crateo.auth.core.service.session;

import static com.crateo.auth.core.constant.password.PasswordConstants.MAX_PASSWORD_LENGTH;

import com.crateo.auth.core.model.session.IssuedTokens;
import com.crateo.auth.core.model.session.SignInResult;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;

/**
 * Signs users in by email and password (design doc §8, PRD protections 1 and 2). A user with one active business is
 * signed in to it; a user with several gets a five-minute selection token and picks one with
 * {@code selectBusiness}. Every outcome is written to the security audit log.
 *
 * <p>No response tells whether an account exists: an unknown email, a wrong password and a user with no active
 * business all get {@code AUTH_INVALID_CREDENTIALS}, and an unknown email still runs one Argon2id check so it takes as
 * long as a wrong password. Sign-ins are limited per client IP, and an email is locked for a while after repeated
 * failures, whether or not it has an account.
 *
 * <p>The work runs in {@code TenantContext.callAsSystem}: these requests carry no access token, and every query filters
 * by user explicitly. No transaction is open while a password is hashed.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SignInService {

    /**
     * Signs in with {@code email} and {@code password}. Guards: the arguments, then the client IP's request budget,
     * then the email's format, then one of the email's sign-in attempts is taken (refused and audited as
     * {@code LOCKED_OUT} when none is left). Then checks the password: a failure keeps the attempt taken, a busy
     * server gives it back, a success clears the email's failures. Then, for a user whose email is not verified,
     * opens no session: audits {@code EMAIL_UNVERIFIED} and has {@code VerificationResendService.resendAfterSignIn}
     * send a new link unless the email's cooldown is running. Otherwise reads the user's active businesses.
     *
     * @param email    the address as typed; trimmed and lower-cased before use
     * @param password the password
     * @param clientIp the caller's IP address
     * @return {@code SignedIn} for a user with one active business, {@code SelectionRequired} with the businesses, or
     * {@code EmailVerificationRequired} for an unverified email
     * @throws ConstraintViolationException when an argument is blank or {@code password} is longer than
     *                                      {@code MAX_PASSWORD_LENGTH}
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the email is malformed,
     *                                      {@code COMMON_RATE_LIMITED} when the IP or the email has no attempts left,
     *                                      {@code AUTH_INVALID_CREDENTIALS} when the email or password is wrong or the
     *                                      user has no active business, or {@code AUTH_SIGN_IN_BUSY} when no
     *                                      password check slot frees up in time
     */
    SignInResult signIn(@NotBlank String email, @NotBlank @Size(max = MAX_PASSWORD_LENGTH) String password,
                        @NotBlank String clientIp);

    /**
     * Signs in to {@code tenantId}, chosen after a {@code SelectionRequired} sign-in. Guards: the arguments, then
     * the client IP's request budget. Then checks the selection token and that the user still has an active
     * membership with a role in {@code tenantId}; a failure of either is audited as {@code INVALID_SELECTION}.
     *
     * @param selectionToken the token from the sign-in response
     * @param tenantId       the chosen business
     * @param clientIp       the caller's IP address
     * @return the session's tokens
     * @throws ConstraintViolationException when an argument is null or blank
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} when the IP has no requests left, or
     *                                      {@code AUTH_INVALID_BUSINESS_SELECTION} when the token is invalid or
     *                                      expired, or the user has no active membership in {@code tenantId}
     */
    IssuedTokens selectBusiness(@NotBlank String selectionToken, @NotNull TenantId tenantId, @NotBlank String clientIp);
}
