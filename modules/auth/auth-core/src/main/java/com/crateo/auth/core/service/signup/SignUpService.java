package com.crateo.auth.core.service.signup;

import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Signs up the owner of a new business (PRD M1 AC1, design doc §7). The request writes the user, unverified, and a
 * {@code sign_up} row in one transaction; once it commits, {@code SignUpSagaService} creates the business, its
 * default location, the Owner membership, and sends the verification email, on a pool of its own.
 *
 * <p>No response tells whether an account exists: when the email already has one, nothing is written and the caller
 * gets the same answer as for a new account, while the account's owner is emailed about it in the background
 * ({@code VerificationResendService.sendAfterSignUp}): a new verification link that says the account exists when the
 * email is unverified, or a sign-in link when it is verified. The password is hashed either way, before any
 * transaction, so both take about as long. Sign-ups are limited per client IP. Every outcome is written to the
 * security audit log.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SignUpService {

    /**
     * Signs up {@code request}'s owner: guard, the IP's sign-up limit; normalises the email (trimmed, lower-cased) and
     * the names (trimmed; blank other names become none); hashes the password; then, in the system scope, writes the
     * user and the sign-up unless the email already has an account, including one written by a sign-up running at the
     * same moment, whose owner is then emailed about it. Call it with no {@code TenantContext} scope.
     *
     * @param request  the sign-up form
     * @param clientIp the caller's IP address
     * @throws ConstraintViolationException when {@code request} is null or invalid, or {@code clientIp} is blank
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} when the IP is over its limit,
     *                                      {@code COMMON_VALIDATION_FAILED} when the email is not shaped like one once
     *                                      trimmed, or {@code AUTH_SIGN_IN_BUSY} when no hashing slot frees up in time
     */
    void signUp(@NotNull @Valid SignUpReq request, @NotBlank String clientIp);
}
