package com.crateo.auth.core.dto.response.password;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * Body of {@code POST /password/reset}, so the "check your inbox" screen can enable its resend button at the right
 * time. The same for every address, so it never tells whether an account exists.
 *
 * @param resendAvailableAt when the next reset link may be asked for
 */
public record PasswordResetRes(@NotNull Instant resendAvailableAt) {
}
