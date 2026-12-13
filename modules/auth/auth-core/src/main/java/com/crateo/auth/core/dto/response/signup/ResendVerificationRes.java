package com.crateo.auth.core.dto.response.signup;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * Body of {@code POST /email/verify/resend}, so the "check your inbox" screen can enable its resend button at the
 * right time. The same for every address, so it never tells whether an account exists.
 *
 * @param resendAvailableAt when the next verification email may be asked for
 */
public record ResendVerificationRes(@NotNull Instant resendAvailableAt) {
}
