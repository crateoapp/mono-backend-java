package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MembershipGrant;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code MembershipRepo}'s queries against the real auth schema: grants of only {@code ACTIVE} memberships of
 * the given user, with at least one role, across every business in the system scope and only one business in that
 * business's tenant scope; and the status of an email's membership in one business.
 */
@Tag(INTEGRATION)
class MembershipRepoIntegrationTest {

    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final String UNKNOWN_EMAIL = "nobody@example.com";
    private static final String DEACTIVATE_JPQL = "UPDATE Membership m SET m.status = :status WHERE m.id = :id";
    private static final String PARAM_STATUS = "status";
    private static final String PARAM_ID = "id";
    private static final String ACTIVE = MembershipStatus.ACTIVE.name();

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final MembershipRepo membershipRepo = moduleDatabase.repository(MembershipRepo.class);

    private final UUID userId = Ids.newId();
    private final UUID otherUserId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID locationId = Ids.newId();

    /**
     * Empties the auth tables and saves the two users every test uses.
     */
    @BeforeEach
    void seedUsers() {
        moduleDatabase.deleteAll();
        moduleDatabase.persist(new AppUser(userId, NOW, identity(EMAIL), PASSWORD_HASH),
                new AppUser(otherUserId, NOW, identity(OTHER_EMAIL), PASSWORD_HASH));
    }

    /**
     * {@code findGrants} returns one grant per role of the user's active memberships, across businesses, without an
     * auth version.
     */
    @Test
    void findGrantsReturnsEveryRoleOfActiveMemberships() {
        UUID membershipId = saveMembership(userId, businessId);
        UUID otherMembershipId = saveMembership(userId, otherBusinessId);
        saveRole(membershipId, businessId, ALL_LOCATIONS_ID, Role.OWNER);
        saveRole(membershipId, businessId, locationId, Role.SALES);
        saveRole(otherMembershipId, otherBusinessId, ALL_LOCATIONS_ID, Role.MANAGER);

        List<MembershipGrant> grants = moduleDatabase.inTransaction(() -> membershipRepo.findGrants(userId, ACTIVE));

        assertThat(grants).containsExactlyInAnyOrder(
                new MembershipGrant(businessId, ALL_LOCATIONS_ID, Role.OWNER.name()),
                new MembershipGrant(businessId, locationId, Role.SALES.name()),
                new MembershipGrant(otherBusinessId, ALL_LOCATIONS_ID, Role.MANAGER.name()));
    }

    /**
     * {@code findGrants} leaves out deactivated memberships, memberships with no role and other users' memberships.
     */
    @Test
    void findGrantsSkipsDeactivatedRolelessAndOtherUsers() {
        UUID deactivatedId = saveMembership(userId, businessId);
        saveRole(deactivatedId, businessId, ALL_LOCATIONS_ID, Role.OWNER);
        deactivate(deactivatedId);
        saveMembership(userId, otherBusinessId);
        UUID otherUsersId = saveMembership(otherUserId, businessId);
        saveRole(otherUsersId, businessId, ALL_LOCATIONS_ID, Role.OWNER);

        List<MembershipGrant> grants = moduleDatabase.inTransaction(() -> membershipRepo.findGrants(userId, ACTIVE));

        assertThat(grants).isEmpty();
    }

    /**
     * In a business's tenant scope, {@code findGrants} returns only that business's roles: Hibernate filters both
     * joined tables by {@code business_id}.
     */
    @Test
    void findGrantsInTenantScopeSeesOnlyThatBusiness() {
        UUID membershipId = saveMembership(userId, businessId);
        UUID otherMembershipId = saveMembership(userId, otherBusinessId);
        saveRole(membershipId, businessId, locationId, Role.ACCOUNTANT);
        saveRole(otherMembershipId, otherBusinessId, ALL_LOCATIONS_ID, Role.OWNER);

        List<MembershipGrant> grants = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRepo.findGrants(userId, ACTIVE));

        assertThat(grants).containsExactly(new MembershipGrant(businessId, locationId, Role.ACCOUNTANT.name()));
    }

    /**
     * {@code findStatusByEmail} returns the status of the email's membership in the business, whether active or
     * deactivated, and empty for another business or an email with no account.
     */
    @Test
    void findStatusByEmailReadsAnyStatus() {
        saveMembership(userId, businessId);
        deactivate(saveMembership(otherUserId, businessId));

        assertThat(moduleDatabase.inTransaction(() -> membershipRepo.findStatusByEmail(EMAIL, businessId)))
                .contains(ACTIVE);
        assertThat(moduleDatabase.inTransaction(() -> membershipRepo.findStatusByEmail(OTHER_EMAIL, businessId)))
                .contains(MembershipStatus.DEACTIVATED.name());
        assertThat(moduleDatabase.inTransaction(() -> membershipRepo.findStatusByEmail(EMAIL, otherBusinessId)))
                .isEmpty();
        assertThat(moduleDatabase.inTransaction(() -> membershipRepo.findStatusByEmail(UNKNOWN_EMAIL, businessId)))
                .isEmpty();
    }

    /**
     * The saved membership and role read back through the entities with every column as written.
     */
    @Test
    void savedMembershipAndRoleReadBack() {
        UUID membershipId = saveMembership(userId, businessId);
        UUID roleId = saveRole(membershipId, businessId, locationId, Role.PROCUREMENT);

        Membership membership = moduleDatabase.inTransaction(() -> membershipRepo.findById(membershipId).orElseThrow());
        MembershipRole role = moduleDatabase.inTransaction(() -> moduleDatabase.find(MembershipRole.class, roleId));

        assertThat(membership.getId()).isEqualTo(membershipId);
        assertThat(membership.getBusinessId()).isEqualTo(businessId);
        assertThat(membership.getUserId()).isEqualTo(userId);
        assertThat(membership.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membership.getCreatedAt()).isEqualTo(NOW);
        assertThat(membership.getUpdatedAt()).isEqualTo(NOW);
        assertThat(membership.getVersion()).isZero();
        assertThat(role.getId()).isEqualTo(roleId);
        assertThat(role.getMembershipId()).isEqualTo(membershipId);
        assertThat(role.getBusinessId()).isEqualTo(businessId);
        assertThat(role.getLocationId()).isEqualTo(locationId);
        assertThat(role.getRole()).isEqualTo(Role.PROCUREMENT);
    }

    /**
     * Saves an {@code ACTIVE} membership of {@code memberId} in {@code business}.
     *
     * @param memberId the user
     * @param business the business
     * @return the membership's id
     */
    private UUID saveMembership(UUID memberId, UUID business) {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Membership(id, business, memberId, NOW));
        return id;
    }

    /**
     * Saves {@code role} at {@code location} for membership {@code membershipId}.
     *
     * @param membershipId the membership
     * @param business     the membership's business
     * @param location     the location, or {@code ALL_LOCATIONS_ID}
     * @param role         the role
     * @return the role row's id
     */
    private UUID saveRole(UUID membershipId, UUID business, UUID location, Role role) {
        UUID id = Ids.newId();
        moduleDatabase.persist(new MembershipRole(id, membershipId, business, location, role));
        return id;
    }

    /**
     * Sets membership {@code membershipId} to {@code DEACTIVATED}; no entity method does this yet.
     *
     * @param membershipId the membership
     */
    private void deactivate(UUID membershipId) {
        moduleDatabase.execute(DEACTIVATE_JPQL,
                Map.of(PARAM_STATUS, MembershipStatus.DEACTIVATED.name(), PARAM_ID, membershipId));
    }
}
