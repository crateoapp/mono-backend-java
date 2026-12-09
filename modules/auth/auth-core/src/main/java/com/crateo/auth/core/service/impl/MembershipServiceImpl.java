package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MembershipGrant;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.MembershipService;
import com.crateo.platform.contracts.security.Role;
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
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code MembershipService}.
 */
@Service
public class MembershipServiceImpl implements MembershipService {

    private final MembershipRepo membershipRepo;
    private final AppUserRepo appUserRepo;

    /**
     * Creates the service.
     *
     * @param membershipRepo the membership rows
     * @param appUserRepo    the user rows, for the authorization version
     */
    public MembershipServiceImpl(MembershipRepo membershipRepo, AppUserRepo appUserRepo) {
        this.membershipRepo = membershipRepo;
        this.appUserRepo = appUserRepo;
    }

    @Override
    @AuthTransactional(readOnly = true)
    public Map<UUID, Map<String, Role>> activeAccess(UUID userId) {
        return byBusiness(membershipRepo.findGrants(userId, MembershipStatus.ACTIVE.name()));
    }

    @Override
    @AuthTransactional(readOnly = true)
    public Optional<Map<String, Role>> activeAccess(UUID userId, UUID businessId) {
        return activeAcl(userId, businessId);
    }

    @Override
    @AuthTransactional(readOnly = true)
    public Optional<SessionAccess> sessionAccess(UUID userId, UUID businessId) {
        Optional<Map<String, Role>> acl = activeAcl(userId, businessId);
        if (acl.isEmpty()) {
            return Optional.empty();
        }
        return appUserRepo.findById(userId)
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
        List<MembershipGrant> grants = membershipRepo.findGrants(userId, businessId, MembershipStatus.ACTIVE.name());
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
