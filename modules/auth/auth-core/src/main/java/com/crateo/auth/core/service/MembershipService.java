package com.crateo.auth.core.service;

import com.crateo.auth.core.model.SessionAccess;
import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Reads what a user may do: for each business with an active membership, the role per location, in the shape of the
 * access token's {@code acl} claim ({@code "*"} for every location, otherwise the location ID). A membership with no
 * role grants nothing and is left out.
 *
 * <p>Callers run these reads in {@code TenantContext.callAsSystem}: sign-in and refresh know no tenant yet, and every
 * query filters by user (and business) explicitly.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface MembershipService {

    /**
     * Returns the access of every active membership of {@code userId}, in one query. O(n) in the user's roles.
     *
     * @param userId the user
     * @return the role per location, keyed by business; empty when the user has no active membership with a role
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code userId} is null
     */
    Map<UUID, Map<String, Role>> activeAccess(@NotNull UUID userId);

    /**
     * Returns the access of {@code userId}'s membership in {@code businessId}, when it is active.
     *
     * @param userId     the user
     * @param businessId the business
     * @return the role per location, or empty when there is no active membership with a role
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    Optional<Map<String, Role>> activeAccess(@NotNull UUID userId, @NotNull UUID businessId);

    /**
     * Returns what an access token for {@code userId} in {@code businessId} carries: the active membership's role per
     * location and the user's current authorization version, read in one read-only transaction.
     *
     * @param userId     the user
     * @param businessId the business
     * @return the session's access, or empty when the user is gone or has no active membership with a role there
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    Optional<SessionAccess> sessionAccess(@NotNull UUID userId, @NotNull UUID businessId);
}
