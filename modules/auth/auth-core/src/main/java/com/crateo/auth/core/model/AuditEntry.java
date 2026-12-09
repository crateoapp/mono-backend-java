package com.crateo.auth.core.model;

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
 */
public record AuditEntry(
        @NotNull AuditAction action,
        @NotNull AuditOutcome outcome,
        @Nullable UUID userId,
        @Nullable UUID businessId,
        @Nullable String clientIp
) {
}
