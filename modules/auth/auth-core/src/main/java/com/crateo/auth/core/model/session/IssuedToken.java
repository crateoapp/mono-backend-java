package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.constant.session.TokenConstants.ISSUED_TOKEN_TO_STRING_FORMAT;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * A token handed to the client, with its expiry.
 *
 * @param value     the token, sent to the client and never logged
 * @param expiresAt when it stops being accepted
 */
public record IssuedToken(@NotBlank String value, @NotNull Instant expiresAt) {

    /**
     * Describes the token without its value, so a token never reaches a log.
     *
     * @return the expiry only
     */
    @Override
    public String toString() {
        return String.format(ISSUED_TOKEN_TO_STRING_FORMAT, expiresAt);
    }
}
