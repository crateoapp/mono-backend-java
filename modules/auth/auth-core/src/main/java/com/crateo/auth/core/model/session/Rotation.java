package com.crateo.auth.core.model.session;

import com.crateo.auth.core.enums.AuditOutcome;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * How exchanging a refresh token ended. A refusal is a result, not an exception, so a family revoked on the way
 * (reuse, lost membership) commits with the transaction instead of rolling back.
 */
public sealed interface Rotation {

    /**
     * The token was exchanged: the next refresh token of the family, and the access for the new access token.
     *
     * @param refresh the next refresh token
     * @param access  what the new access token carries
     */
    record Rotated(@NotNull @Valid IssuedToken refresh, @NotNull @Valid SessionAccess access) implements Rotation {
    }

    /**
     * The token was refused.
     *
     * @param outcome why, for the audit log
     * @param owner   who the token belonged to, when it was found
     */
    record Rejected(@NotNull AuditOutcome outcome, @Nullable TokenOwner owner) implements Rotation {
    }
}
