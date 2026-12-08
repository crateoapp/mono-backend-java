package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.auth.core.constant.UserConstants.FIELD_REPOSITORY;
import static com.crateo.auth.core.constant.UserConstants.FIELD_USERS;
import static com.crateo.auth.core.constant.UserConstants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MembershipGrant;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.MembershipService;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Reads what a user may do: for each business with an active membership, the role per location, in the shape of the
 * access token's {@code acl} claim ({@code "*"} for every location, otherwise the location ID). A membership with no
 * role grants nothing and is left out.
 *
 * <p>Callers run these reads in {@code TenantContext.callAsSystem}: sign-in and refresh know no tenant yet, and every
 * query filters by user (and business) explicitly.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code MembershipService}. The
 * {@code Guards} checks remain for direct calls that bypass the proxy.
 */
@Service
public class MembershipServiceImpl implements MembershipService {

    private final MembershipRepo repository;
    private final AppUserRepo users;

    /**
     * Creates the service.
     *
     * @param repository the membership rows
     * @param users      the user rows, for the authorization version
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public MembershipServiceImpl(@NotNull MembershipRepo repository, @NotNull AppUserRepo users) {
        Guards.requireNonNull(repository, FIELD_REPOSITORY);
        Guards.requireNonNull(users, FIELD_USERS);
        this.repository = repository;
        this.users = users;
    }

    @Override
    @AuthTransactional(readOnly = true)
    public Map<UUID, Map<String, Role>> activeAccess(UUID userId) {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        return byBusiness(repository.findGrants(userId, MembershipStatus.ACTIVE.name()));
    }

    @Override
    @AuthTransactional(readOnly = true)
    public Optional<Map<String, Role>> activeAccess(UUID userId, UUID businessId) {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        return activeAcl(userId, businessId);
    }

    @Override
    @AuthTransactional(readOnly = true)
    public Optional<SessionAccess> sessionAccess(UUID userId, UUID businessId) {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Optional<Map<String, Role>> acl = activeAcl(userId, businessId);
        if (acl.isEmpty()) {
            return Optional.empty();
        }
        return users.findById(userId)
                .map(user -> new SessionAccess(userId, businessId, acl.get(), user.getAuthVersion()));
    }

    /**
     * Reads the role per location of {@code userId}'s active membership in {@code businessId}, in the caller's
     * transaction.
     *
     * @param userId     the user
     * @param businessId the business
     * @return the role per location, or empty when there is no active membership with a role
     */
    private Optional<Map<String, Role>> activeAcl(UUID userId, UUID businessId) {
        List<MembershipGrant> grants = repository.findGrants(userId, businessId, MembershipStatus.ACTIVE.name());
        return Optional.ofNullable(byBusiness(grants).get(businessId));
    }

    /**
     * Groups {@code grants} by business, then by location key.
     *
     * @param grants the rows
     * @return unmodifiable maps of role per location, keyed by business
     */
    private static Map<UUID, Map<String, Role>> byBusiness(List<MembershipGrant> grants) {
        Map<UUID, Map<String, Role>> access = HashMap.newHashMap(grants.size());
        grants.forEach(grant -> access.computeIfAbsent(grant.businessId(), business -> new HashMap<>())
                .put(locationKey(grant.locationId()), grant.role()));
        Map<UUID, Map<String, Role>> copy = HashMap.newHashMap(access.size());
        access.forEach((business, roles) -> copy.put(business, Map.copyOf(roles)));
        return Map.copyOf(copy);
    }

    /**
     * Returns the {@code acl} key of {@code locationId}: {@code "*"} for every location, otherwise the ID as text.
     *
     * @param locationId the stored location
     * @return the key
     */
    private static String locationKey(UUID locationId) {
        return ALL_LOCATIONS_ID.equals(locationId) ? ALL_LOCATIONS : locationId.toString();
    }
}
