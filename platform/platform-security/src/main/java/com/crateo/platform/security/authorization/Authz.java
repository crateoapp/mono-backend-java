package com.crateo.platform.security.authorization;

import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.AUTHZ_BEAN;

import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The permission checks every module uses (design doc §8), registered as the {@code authz} bean so
 * {@code @PreAuthorize} can call it: {@code @PreAuthorize("@authz.can('STOCK_ADJUST', #cmd.locationId())")}.
 * Spring turns the permission's name into the {@code Permission}, so a misspelt name fails the call.
 *
 * <p>Answers from the signed-in user's {@code acl} (a role per location, or one for every location as {@code *}) and
 * the {@code PermissionMatrix}. Fails closed: no signed-in user, or no location to check, means no. It does not check
 * tenancy: a location of another business passes for an Owner, and the module's tenant-scoped lookup then finds
 * nothing (404). Each check walks the {@code acl}, which holds a handful of entries.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 * Registered only in a servlet web application, like the method security that calls it.
 */
@Component(AUTHZ_BEAN)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Validated
public class Authz {

    private static final Logger log = LoggerFactory.getLogger(Authz.class);

    /**
     * Tells whether the signed-in user holds {@code permission} anywhere. Use it for actions that belong to no
     * location (business settings, customers); where a location applies, use {@code can(permission, locationId)}, as
     * this check also passes for a permission held at a single assigned location.
     *
     * @param permission the permission
     * @return {@code true} when some role in the user's {@code acl} holds {@code permission}
     * @throws ConstraintViolationException when {@code permission} is null
     */
    public boolean can(@NotNull Permission permission) {
        boolean allowed = grantsOf(permission).findAny().isPresent();
        logRefusal(allowed, permission, null);
        return allowed;
    }

    /**
     * Tells whether the signed-in user holds {@code permission} at {@code locationId}: through a role held for
     * {@code *}, a role holding it at every location, or the role held at {@code locationId}.
     *
     * @param permission the permission
     * @param locationId the location acted on; null is never allowed
     * @return {@code true} when the user may use {@code permission} at {@code locationId}
     * @throws ConstraintViolationException when {@code permission} is null
     */
    public boolean can(@NotNull Permission permission, @Nullable UUID locationId) {
        boolean allowed = Objects.nonNull(locationId)
                && grantsOf(permission).anyMatch(grant -> grant.covers(locationId.toString()));
        logRefusal(allowed, permission, locationId);
        return allowed;
    }

    /**
     * Returns where the signed-in user may use {@code permission}, for filtering lists.
     *
     * @param permission the permission
     * @return every location when a grant reaches them all; otherwise the assigned locations that grant it, none when
     *         no role grants it or no user is signed in
     * @throws ConstraintViolationException when {@code permission} is null
     */
    public LocationAccess locations(@NotNull Permission permission) {
        List<Grant> grants = grantsOf(permission).toList();
        if (grants.stream().anyMatch(Grant::everywhere)) {
            return LocationAccess.all();
        }
        return LocationAccess.only(assignedLocations(grants));
    }

    /**
     * Returns the signed-in user's {@code acl} entries whose role holds {@code permission}, with where it reaches.
     *
     * @param permission the permission
     * @return the grants; none when no user is signed in
     */
    private static Stream<Grant> grantsOf(Permission permission) {
        return CrateoAuthentication.currentPrincipal().stream()
                .flatMap(principal -> principal.acl().entrySet().stream())
                .flatMap(entry -> grantOf(entry, permission).stream());
    }

    /**
     * Returns the grant one {@code acl} entry gives for {@code permission}.
     *
     * @param entry      the location key ({@code *} or a location ID) and the role held there
     * @param permission the permission
     * @return the grant, or empty when the role does not hold {@code permission}
     */
    private static Optional<Grant> grantOf(Map.Entry<String, Role> entry, Permission permission) {
        return PermissionMatrix.reachOf(entry.getValue(), permission).map(reach -> new Grant(entry.getKey(), reach));
    }

    /**
     * Collects the locations of {@code grants}, none of which reaches every location.
     *
     * @param grants the grants, each keyed by a location ID
     * @return the location IDs
     */
    private static Set<UUID> assignedLocations(List<Grant> grants) {
        return grants.stream().map(grant -> UUID.fromString(grant.location())).collect(Collectors.toSet());
    }

    /**
     * Logs a refused check at {@code DEBUG}. The user and business are already in the logging context.
     *
     * @param allowed    whether the check passed; nothing is logged when it did
     * @param permission the permission checked
     * @param locationId the location checked, or null for none
     */
    private static void logRefusal(boolean allowed, Permission permission, @Nullable UUID locationId) {
        if (!allowed) {
            log.debug("Refused permission {} at location {}", permission, locationId);
        }
    }

    /**
     * One {@code acl} entry's hold on a permission.
     *
     * @param location the {@code acl} key: {@code *} or a canonical location ID
     * @param reach    where the role holds the permission
     */
    private record Grant(String location, Reach reach) {

        /**
         * Tells whether this grant reaches every location: the role is held for {@code *}, or holds the permission
         * everywhere.
         *
         * @return {@code true} when every location is reached
         */
        boolean everywhere() {
            return ALL_LOCATIONS.equals(location) || reach == Reach.ALL;
        }

        /**
         * Tells whether this grant reaches {@code locationId}.
         *
         * @param locationId the canonical location ID
         * @return {@code true} when it reaches every location, or is held at {@code locationId}
         */
        boolean covers(String locationId) {
            return everywhere() || location.equals(locationId);
        }
    }
}
