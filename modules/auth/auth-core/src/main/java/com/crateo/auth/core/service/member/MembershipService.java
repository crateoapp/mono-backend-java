package com.crateo.auth.core.service.member;

import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Reads a user's access per business, cached in Redis. Call it in {@code TenantContext.callAsSystem}, outside a
 * transaction.
 */
@Validated
public interface MembershipService {

    /**
     * Returns {@code userId}'s role per location in each business where they are an active member, from the cache or
     * MySQL.
     *
     * @param userId the user
     * @return the role per location, keyed by business; empty when the user has no active membership with a role
     * @throws ConstraintViolationException when {@code userId} is null
     */
    Map<UUID, Map<String, Role>> activeAccess(@NotNull UUID userId);

    /**
     * Returns what an access token for {@code userId} in {@code tenantId} carries: the authorization version, names,
     * email and role per location.
     *
     * @param userId   the user
     * @param tenantId the business
     * @return the session's access, or empty when the user is gone or has no active membership with a role there
     * @throws ConstraintViolationException when an argument is null
     */
    Optional<SessionAccess> sessionAccess(@NotNull UUID userId, @NotNull TenantId tenantId);

    /**
     * Drops {@code userId}'s cached access. Call it after every committed change to their memberships or roles.
     *
     * @param userId the user
     * @return {@code false} when Redis failed, so the old access may be served until the entry expires
     * @throws ConstraintViolationException when {@code userId} is null
     */
    boolean evictAccess(@NotNull UUID userId);
}
