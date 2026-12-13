package com.crateo.auth.core.model.session;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Who a refresh token belongs to, for the audit log.
 *
 * @param userId   the user
 * @param tenantId the business the session is for
 */
public record TokenOwner(@NotNull UUID userId, @NotNull TenantId tenantId) {

    /**
     * Builds the owner from a {@code RefreshToken} row's columns, wrapping {@code businessId} in a {@code TenantId}.
     *
     * @param userId     the user
     * @param businessId the business the session is for
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code businessId} is null
     */
    public TokenOwner(@NotNull UUID userId, @NotNull UUID businessId) {
        this(userId, TenantId.of(businessId));
    }
}
