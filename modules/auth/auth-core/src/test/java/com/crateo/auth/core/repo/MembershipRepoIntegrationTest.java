package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.MemberRow;
import com.crateo.auth.core.model.member.MembershipGrant;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;

/**
 * Runs {@code MembershipRepo}'s queries against the real auth schema: grants of only {@code ACTIVE} memberships of
 * the given user, with at least one role, across every business in the system scope and only one business in that
 * business's tenant scope; the status of an email's or user's membership in one business; the owner lock; the
 * status change; and the page of a business's members in either direction.
 */
@Tag(INTEGRATION)
class MembershipRepoIntegrationTest {

    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final String UNKNOWN_EMAIL = "nobody@example.com";
    private static final String CLERK_EMAIL = "clerk@example.com";
    private static final int ONE_ROW = 1;
    private static final Instant LATER = NOW.plus(Duration.ofSeconds(1));
    private static final String DEACTIVATED = MembershipStatus.DEACTIVATED.name();
    private static final String DEACTIVATE_JPQL = "UPDATE Membership m SET m.status = :status WHERE m.id = :id";
    private static final String PARAM_STATUS = "status";
    private static final String PARAM_ID = "id";
    private static final String ACTIVE = MembershipStatus.ACTIVE.name();
    private static final int PAGE_LIMIT = 2;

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
     * {@code lockByRole} returns only the business's active memberships holding the role: not a deactivated owner, a
     * member with another role, or another business's owner.
     */
    @Test
    void lockByRoleReadsOnlyActiveHolders() {
        UUID clerkId = Ids.newId();
        moduleDatabase.persist(new AppUser(clerkId, NOW, identity(CLERK_EMAIL), PASSWORD_HASH));
        UUID ownerMembershipId = saveMembership(userId, businessId);
        saveRole(ownerMembershipId, businessId, ALL_LOCATIONS_ID, Role.OWNER);
        UUID goneOwnerId = saveMembership(otherUserId, businessId);
        saveRole(goneOwnerId, businessId, ALL_LOCATIONS_ID, Role.OWNER);
        deactivate(goneOwnerId);
        saveRole(saveMembership(clerkId, businessId), businessId, locationId, Role.SALES);
        saveRole(saveMembership(clerkId, otherBusinessId), otherBusinessId, ALL_LOCATIONS_ID, Role.OWNER);

        List<UUID> owners = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRepo.lockByRole(Role.OWNER.name(), ACTIVE, businessId).stream()
                        .map(Membership::getId)
                        .toList());

        assertThat(owners).containsExactly(ownerMembershipId);
    }

    /**
     * {@code changeStatus} changes the business's membership only from the given status, bumping its update time and
     * version, and leaves it alone for another business or once the status moved on.
     */
    @Test
    void changeStatusMovesOnlyMatchingMembership() {
        UUID membershipId = saveMembership(userId, businessId);

        int otherBusiness = changeStatus(otherBusinessId, ACTIVE, DEACTIVATED);
        int deactivated = changeStatus(businessId, ACTIVE, DEACTIVATED);
        int again = changeStatus(businessId, ACTIVE, DEACTIVATED);

        assertThat(otherBusiness).isEqualTo(NO_ROWS_CHANGED);
        assertThat(deactivated).isEqualTo(ONE_ROW);
        assertThat(again).isEqualTo(NO_ROWS_CHANGED);
        Membership membership = moduleDatabase.inTransaction(() -> membershipRepo.findById(membershipId).orElseThrow());
        assertThat(membership.getStatus()).isEqualTo(MembershipStatus.DEACTIVATED);
        assertThat(membership.getUpdatedAt()).isEqualTo(LATER);
        assertThat(membership.getVersion()).isOne();
    }

    /**
     * {@code findStatus} reads the user's status in the business, and is empty for a non-member.
     */
    @Test
    void findStatusReadsMembersStatus() {
        deactivate(saveMembership(userId, businessId));

        assertThat(moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRepo.findStatus(userId, businessId))).contains(DEACTIVATED);
        assertThat(moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> membershipRepo.findStatus(otherUserId, businessId))).isEmpty();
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
     * {@code findPage} newest first reads only the business's members, at most the limit, below the upper bound, with
     * each member's user details joined in.
     */
    @Test
    void findPageReadsBusinessMembersNewestFirst() {
        UUID clerkId = Ids.newId();
        moduleDatabase.persist(new AppUser(clerkId, NOW, identity(CLERK_EMAIL), PASSWORD_HASH));
        UUID firstId = saveMembership(userId, businessId);
        UUID secondId = saveMembership(otherUserId, businessId);
        UUID thirdId = saveMembership(clerkId, businessId);
        saveMembership(userId, otherBusinessId);

        List<MemberRow> firstPage = findPage(Sort.Direction.DESC, LOWEST_ID, HIGHEST_ID, null);
        List<MemberRow> secondPage = findPage(Sort.Direction.DESC, LOWEST_ID, secondId, null);

        assertThat(firstPage).extracting(MemberRow::membershipId).containsExactly(thirdId, secondId);
        assertThat(firstPage.getFirst()).isEqualTo(new MemberRow(thirdId, clerkId, FIRST_NAME, LAST_NAME, null,
                CLERK_EMAIL, ACTIVE, NOW));
        assertThat(secondPage).extracting(MemberRow::membershipId).containsExactly(firstId);
    }

    /**
     * {@code findPage} oldest first reads above the lower bound, and a status keeps only members in it.
     */
    @Test
    void findPageReadsAboveLowerBoundInStatus() {
        UUID firstId = saveMembership(userId, businessId);
        UUID secondId = saveMembership(otherUserId, businessId);
        deactivate(secondId);

        List<MemberRow> all = findPage(Sort.Direction.ASC, LOWEST_ID, HIGHEST_ID, null);
        List<MemberRow> afterFirst = findPage(Sort.Direction.ASC, firstId, HIGHEST_ID, null);
        List<MemberRow> active = findPage(Sort.Direction.ASC, LOWEST_ID, HIGHEST_ID, ACTIVE);

        assertThat(all).extracting(MemberRow::membershipId).containsExactly(firstId, secondId);
        assertThat(afterFirst).extracting(MemberRow::membershipId).containsExactly(secondId);
        assertThat(afterFirst.getFirst().status()).isEqualTo(MembershipStatus.DEACTIVATED);
        assertThat(active).extracting(MemberRow::membershipId).containsExactly(firstId);
    }

    /**
     * Runs {@code findPage} for {@code businessId}, at most {@code PAGE_LIMIT} rows, in its tenant scope, as
     * {@code MemberQueryService} calls it.
     *
     * @param direction the order by ID
     * @param lower     the exclusive lower ID bound
     * @param upper     the exclusive upper ID bound
     * @param status    the status name to keep, or {@code null} for every status
     * @return the rows
     */
    private List<MemberRow> findPage(Sort.Direction direction, UUID lower, UUID upper, String status) {
        return moduleDatabase.inTransaction(TenantId.of(businessId), () -> membershipRepo.findPage(
                Sort.by(direction, ID_ATTRIBUTE), Limit.of(PAGE_LIMIT), lower, upper, status, businessId));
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
     * Runs {@code changeStatus} of {@code userId} in {@code business} from {@code from} to {@code to} at
     * {@code LATER}, in the business's tenant scope as {@code MemberRecordService} calls it.
     *
     * @param business the business
     * @param from     the status to change from
     * @param to       the new status
     * @return the rows changed
     */
    private int changeStatus(UUID business, String from, String to) {
        return moduleDatabase.inTransaction(TenantId.of(business),
                () -> membershipRepo.changeStatus(to, LATER, from, userId, business));
    }

    /**
     * Sets membership {@code membershipId} to {@code DEACTIVATED} directly, so a test can set up a deactivated member.
     *
     * @param membershipId the membership
     */
    private void deactivate(UUID membershipId) {
        moduleDatabase.execute(DEACTIVATE_JPQL,
                Map.of(PARAM_STATUS, MembershipStatus.DEACTIVATED.name(), PARAM_ID, membershipId));
    }
}
