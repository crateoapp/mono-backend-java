package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.model.member.HeldRole;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code MembershipRoleRepo}'s queries against the real auth schema: the roles one member holds in one business,
 * the roles of a page of memberships, deleting only one membership's roles, and replacing a role at the same
 * location in one transaction.
 */
@Tag(INTEGRATION)
class MembershipRoleRepoIntegrationTest {

    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final int TWO_ROWS = 2;

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final MembershipRoleRepo membershipRoleRepo = moduleDatabase.repository(MembershipRoleRepo.class);

    private final UUID userId = Ids.newId();
    private final UUID otherUserId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final UUID apapaId = Ids.newId();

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
     * {@code findHeld} returns every role of the member's membership in the business, with its ID, and none of their
     * roles in another business or another member's roles.
     */
    @Test
    void findHeldReadsOnlyMembersRolesInBusiness() {
        UUID membershipId = saveMembership(userId, businessId);
        saveRole(membershipId, businessId, ikejaId, Role.MANAGER);
        saveRole(membershipId, businessId, apapaId, Role.SALES);
        saveRole(saveMembership(userId, otherBusinessId), otherBusinessId, ALL_LOCATIONS_ID, Role.OWNER);
        saveRole(saveMembership(otherUserId, businessId), businessId, ikejaId, Role.SALES);

        List<HeldRole> held = findHeld(userId);

        assertThat(held).containsExactlyInAnyOrder(new HeldRole(membershipId, ikejaId, Role.MANAGER.name()),
                new HeldRole(membershipId, apapaId, Role.SALES.name()));
    }

    /**
     * {@code findHeld} is empty for a user with no membership in the business.
     */
    @Test
    void findHeldIsEmptyForNonMember() {
        saveRole(saveMembership(userId, otherBusinessId), otherBusinessId, ALL_LOCATIONS_ID, Role.OWNER);

        assertThat(findHeld(userId)).isEmpty();
    }

    /**
     * {@code findByMemberships} returns the roles of only the listed memberships in the business.
     */
    @Test
    void findByMembershipsReadsOnlyListedMembershipsInBusiness() {
        UUID membershipId = saveMembership(userId, businessId);
        UUID unlistedId = saveMembership(otherUserId, businessId);
        UUID elsewhereId = saveMembership(userId, otherBusinessId);
        saveRole(membershipId, businessId, ikejaId, Role.MANAGER);
        saveRole(membershipId, businessId, apapaId, Role.SALES);
        saveRole(unlistedId, businessId, ikejaId, Role.SALES);
        saveRole(elsewhereId, otherBusinessId, ALL_LOCATIONS_ID, Role.OWNER);

        List<HeldRole> held = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRoleRepo.findByMemberships(businessId, List.of(membershipId, elsewhereId)));

        assertThat(held).containsExactlyInAnyOrder(new HeldRole(membershipId, ikejaId, Role.MANAGER.name()),
                new HeldRole(membershipId, apapaId, Role.SALES.name()));
    }

    /**
     * {@code deleteByMembership} deletes only the named membership's roles, and nothing when the business doesn't
     * match.
     */
    @Test
    void deleteByMembershipDeletesOnlyThatMembership() {
        UUID membershipId = saveMembership(userId, businessId);
        saveRole(membershipId, businessId, ikejaId, Role.MANAGER);
        saveRole(membershipId, businessId, apapaId, Role.SALES);
        saveRole(saveMembership(otherUserId, businessId), businessId, ikejaId, Role.SALES);

        int otherBusiness = moduleDatabase.inTransaction(TenantId.of(otherBusinessId),
                () -> membershipRoleRepo.deleteByMembership(membershipId, otherBusinessId));
        int deleted = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRoleRepo.deleteByMembership(membershipId, businessId));

        assertThat(otherBusiness).isEqualTo(NO_ROWS_CHANGED);
        assertThat(deleted).isEqualTo(TWO_ROWS);
        assertThat(findHeld(userId)).isEmpty();
        assertThat(findHeld(otherUserId)).hasSize(1);
    }

    /**
     * Deleting a membership's roles then saving a new role at a kept location, in one transaction as
     * {@code MemberRecordService.changeRoles} does, passes the {@code (membership_id, location_id)} unique index: the
     * delete runs before the insert is flushed.
     */
    @Test
    void replacesRoleAtSameLocationInOneTransaction() {
        UUID membershipId = saveMembership(userId, businessId);
        saveRole(membershipId, businessId, ikejaId, Role.SALES);

        moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            membershipRoleRepo.deleteByMembership(membershipId, businessId);
            return membershipRoleRepo.saveAll(List.of(
                    new MembershipRole(Ids.newId(), membershipId, businessId, ikejaId, Role.MANAGER)));
        });

        assertThat(findHeld(userId)).containsExactly(new HeldRole(membershipId, ikejaId, Role.MANAGER.name()));
    }

    /**
     * Runs {@code findHeld} for {@code member} in the business's tenant scope, as {@code MemberRecordService} does.
     *
     * @param member the user
     * @return the roles they hold in the business
     */
    private List<HeldRole> findHeld(UUID member) {
        return moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRoleRepo.findHeld(member, businessId));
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
     */
    private void saveRole(UUID membershipId, UUID business, UUID location, Role role) {
        moduleDatabase.persist(new MembershipRole(Ids.newId(), membershipId, business, location, role));
    }
}
