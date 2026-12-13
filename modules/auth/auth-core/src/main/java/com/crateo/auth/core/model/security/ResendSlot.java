package com.crateo.auth.core.model.security;

import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.FIELD_UNTIL_NEXT;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;

/**
 * The answer of an email's verification-email cooldown: whether this call may send one, and how long until the next
 * one may go.
 *
 * @param taken     {@code true} when this call took the slot and may send
 * @param untilNext how long until the next slot frees up: the whole cooldown when this call took it, otherwise what
 *                  is left of the current one
 */
public record ResendSlot(boolean taken, @NotNull Duration untilNext) {

    /**
     * Checks {@code untilNext}. Bean Validation doesn't run when a record is built, so this check makes sure no
     * invalid {@code ResendSlot} exists.
     *
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code untilNext} is null
     */
    public ResendSlot {
        Guards.requireNonNull(untilNext, FIELD_UNTIL_NEXT);
    }
}
