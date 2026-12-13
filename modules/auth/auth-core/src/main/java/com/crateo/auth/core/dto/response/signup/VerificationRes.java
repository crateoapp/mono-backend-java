package com.crateo.auth.core.dto.response.signup;

import com.crateo.auth.core.model.session.SignInResult.EmailVerificationRequired;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * The {@code verification} part of a {@code POST /sign-in} answered {@code EMAIL_VERIFICATION_REQUIRED}, so the app
 * can say "we sent you a new link" or "check your inbox", and enable its resend button at {@code resendAvailableAt}.
 *
 * @param emailSent         {@code true} when a verification email is on its way because of this sign-in, or because
 *                          the sign-up is still sending its first one
 * @param resendAvailableAt when the next verification email may be asked for
 */
public record VerificationRes(boolean emailSent, @NotNull Instant resendAvailableAt) {

    /**
     * Builds the response for {@code pending}.
     *
     * @param pending the sign-in result
     * @return the response
     */
    public static VerificationRes of(@NotNull EmailVerificationRequired pending) {
        return new VerificationRes(pending.emailSent(), pending.resendAvailableAt());
    }
}
