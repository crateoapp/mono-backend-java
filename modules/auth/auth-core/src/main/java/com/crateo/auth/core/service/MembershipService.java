package com.crateo.auth.core.service;

import com.crateo.auth.core.model.SessionAccess;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.ConstraintViolationException;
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
 * <p>Each user's access is cached in Redis ({@code crateo:auth:cache:access:<userId>}). Every change to a user's
 * memberships or roles must call {@code evictAccess} after it commits; until then, reads may return the old access.
 * A Redis failure never fails a read: it falls back to MySQL.
 *
 * <p>Callers run these reads in {@code TenantContext.callAsSystem}: sign-in and refresh know no tenant yet, and every
 * query filters by user explicitly. Don't call them inside a transaction: on a cache hit they need none, and a Redis
 * call doesn't belong in one.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface MembershipService {

    /**
     * Returns the access of every active membership of {@code userId}: from the cache, or on a miss from MySQL in one
     * query (O(n) in the user's roles), then cached. An empty result is never cached, so a membership granted later
     * shows at once.
     *
     * @param userId the user
     * @return the role per location, keyed by business; empty when the user has no active membership with a role
     * @throws ConstraintViolationException when {@code userId} is null
     */
    Map<UUID, Map<String, Role>> activeAccess(@NotNull UUID userId);

    /**
     * Returns what an access token for {@code userId} in {@code tenantId} carries: the user's current authorization
     * version, names and email, read from MySQL, then the business's role per location, from {@code activeAccess}.
     * The version is read first, so if access changes in between, the token carries the older version and is refused
     * by the revocation check rather than accepted with old roles.
     *
     * @param userId   the user
     * @param tenantId the business
     * @return the session's access, or empty when the user is gone or has no active membership with a role there
     * @throws ConstraintViolationException when an argument is null
     */
    Optional<SessionAccess> sessionAccess(@NotNull UUID userId, @NotNull TenantId tenantId);

    /**
     * Drops {@code userId}'s cached access, so the next read comes from MySQL, and refuses any write-back from a read
     * that started before. Call it after every committed change to the user's memberships or roles. O(1).
     *
     * @param userId the user
     * @return {@code true} when the cache entry was invalidated; {@code false} when Redis failed, in which case the old
     *         access may be served until the entry's TTL ends
     * @throws ConstraintViolationException when {@code userId} is null
     */
    boolean evictAccess(@NotNull UUID userId);
}
