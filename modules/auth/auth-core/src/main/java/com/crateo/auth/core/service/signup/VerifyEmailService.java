package com.crateo.auth.core.service.signup;

import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;

import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;

/**
 * Verifies a user's email from the link VerificationModule sent (PRD M1: verification before the first sign-in).
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface VerifyEmailService {

    /**
     * Uses {@code token}: guard, the IP's request budget; then VerificationModule checks and uses the token, keyed by
     * the token's SHA-256, so the same link always repeats the first result; then the user is marked verified, unless
     * already. When marking fails after the token was used, the same link verifies again, so the user is never left
     * unverified with a spent link. Audited as {@code SUCCESS} or {@code VERIFICATION_TOKEN_INVALID}. Call it with no
     * {@code TenantContext} scope.
     *
     * @param token    the token from the link
     * @param clientIp the caller's IP address
     * @throws ConstraintViolationException when an argument is blank, or {@code token} is longer than
     *                                      {@code MAX_TOKEN_LENGTH}
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} when the IP has no requests left, or
     *                                      {@code VERIFICATION_TOKEN_INVALID} when the token is unknown, expired,
     *                                      replaced by a newer link, or was used before this key was recorded
     */
    void verify(@NotBlank @Size(max = MAX_TOKEN_LENGTH) String token, @NotBlank String clientIp);
}
