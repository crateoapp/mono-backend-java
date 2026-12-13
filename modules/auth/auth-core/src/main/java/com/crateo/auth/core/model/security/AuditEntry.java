package com.crateo.auth.core.model.security;

import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One security event to record. Never carries an email or a token: an unknown user is recorded with no user.
 *
 * @param action     what was attempted
 * @param outcome    how it ended
 * @param userId     the user, when known
 * @param businessId the business, when known
 * @param clientIp   the caller's IP address, when known; cleared after {@code crateo.auth.cleanup.audit-ip-retention}
 * @param async      whether the request goes on without waiting for the write; set per action, never per outcome
 */
public record AuditEntry(
        @NotNull AuditAction action,
        @NotNull AuditOutcome outcome,
        @Nullable UUID userId,
        @Nullable UUID businessId,
        @Nullable String clientIp,
        boolean async
) {

    /**
     * Same as the canonical constructor, with {@code async} {@code false}.
     *
     * @param action     what was attempted
     * @param outcome    how it ended
     * @param userId     the user, when known
     * @param businessId the business, when known
     * @param clientIp   the caller's IP address, when known
     */
    public AuditEntry(
            @NotNull AuditAction action,
            @NotNull AuditOutcome outcome,
            @Nullable UUID userId,
            @Nullable UUID businessId,
            @Nullable String clientIp
    ) {
        this(action, outcome, userId, businessId, clientIp, false);
    }
}
