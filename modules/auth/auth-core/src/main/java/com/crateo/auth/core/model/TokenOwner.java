package com.crateo.auth.core.model;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Who a refresh token belongs to, for the audit log.
 *
 * @param userId     the user
 * @param businessId the business the session is for
 */
public record TokenOwner(@NotNull UUID userId, @NotNull UUID businessId) {
}
