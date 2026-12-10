package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MembershipGrant;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MembershipServiceImpl} over a stubbed {@code MembershipRepo}: grouping grants into the
 * {@code acl} shape, and the session access read with the user's authorization version.
 */
class MembershipServiceImplTest {

    private static final String ACTIVE = MembershipStatus.ACTIVE.name();

    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MembershipServiceImpl membershipService = new MembershipServiceImpl(membershipRepo);
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID locationId = Ids.newId();
    private final UUID otherLocationId = Ids.newId();

    /**
     * Verifies {@code activeAccess} groups roles by business, keys every-location roles as {@code "*"} and others by
     * location ID, and returns maps callers can't modify.
     */
    @Test
    void activeAccessGroupsByBusinessAndLocation() {
        when(membershipRepo.findGrants(userId, ACTIVE)).thenReturn(List.of(
                new MembershipGrant(businessId, ALL_LOCATIONS_ID, Role.OWNER.name()),
                new MembershipGrant(businessId, locationId, Role.SALES.name()),
                new MembershipGrant(otherBusinessId, otherLocationId, Role.MANAGER.name())));

        Map<UUID, Map<String, Role>> access = membershipService.activeAccess(userId);
        Map<String, Role> businessAccess = access.get(businessId);

        assertThat(access).containsOnlyKeys(businessId, otherBusinessId)
                .containsEntry(businessId, Map.of(ALL_LOCATIONS, Role.OWNER, locationId.toString(), Role.SALES))
                .containsEntry(otherBusinessId, Map.of(otherLocationId.toString(), Role.MANAGER));
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> access.remove(businessId));
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> businessAccess.remove(ALL_LOCATIONS));
    }

    /**
     * Verifies {@code activeAccess} is empty for a user with no active grant.
     */
    @Test
    void activeAccessEmptyWithoutGrants() {
        when(membershipRepo.findGrants(userId, ACTIVE)).thenReturn(List.of());

        assertThat(membershipService.activeAccess(userId)).isEmpty();
    }

    /**
     * Verifies {@code sessionAccess} builds the access token's content from the grants and their
     * {@code authVersion}.
     */
    @Test
    void sessionAccessBuildsFromGrants() {
        TenantId tenantId = TenantId.of(businessId);
        when(membershipRepo.findSessionGrants(userId, ACTIVE, businessId)).thenReturn(List.of(
                new MembershipGrant(businessId, ALL_LOCATIONS_ID, Role.OWNER.name(), AUTH_VERSION),
                new MembershipGrant(businessId, locationId, Role.SALES.name(), AUTH_VERSION)));

        Optional<SessionAccess> access = membershipService.sessionAccess(userId, tenantId);

        assertThat(access).contains(new SessionAccess(userId, tenantId,
                Map.of(ALL_LOCATIONS, Role.OWNER, locationId.toString(), Role.SALES), AUTH_VERSION));
    }

    /**
     * Verifies {@code sessionAccess} is empty when the user has no active membership with a role in the business.
     */
    @Test
    void sessionAccessEmptyWithoutGrants() {
        when(membershipRepo.findSessionGrants(userId, ACTIVE, businessId)).thenReturn(List.of());

        assertThat(membershipService.sessionAccess(userId, TenantId.of(businessId))).isEmpty();
    }
}
