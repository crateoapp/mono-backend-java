package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_LAST_OWNER;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_LAST_OWNER_DEMOTED;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_MEMBER_NOT_FOUND;
import static com.crateo.auth.core.constant.member.MemberConstants.MSG_MEMBER_USER_MISSING;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.HeldRole;
import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/**
 * Unit tests for {@code MemberRecordServiceImpl} with the repositories mocked: the last-owner check on the locked
 * owners, the status change and role replacement, the authorization version raise, and telling an unchanged member
 * apart from a non-member.
 */
class MemberRecordServiceImplTest {

    private static final int ONE_ROW = 1;
    private static final String OWNER = Role.OWNER.name();
    private static final String ACTIVE = MembershipStatus.ACTIVE.name();
    private static final String DEACTIVATED = MembershipStatus.DEACTIVATED.name();

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MembershipRoleRepo membershipRoleRepo = mock(MembershipRoleRepo.class);
    private final MemberRecordServiceImpl memberRecordService =
            new MemberRecordServiceImpl(CLOCK, appUserRepo, membershipRepo, membershipRoleRepo);
    @SuppressWarnings("unchecked")
    private final ArgumentCaptor<List<MembershipRole>> savedRoles = ArgumentCaptor.forClass(List.class);

    private final UUID userId = Ids.newId();
    private final UUID ownerId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID membershipId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final UUID apapaId = Ids.newId();
    private final MemberChange deactivation =
            new MemberChange(userId, MembershipStatus.DEACTIVATED, ownerId, businessId, CLIENT_IP);
    private final MemberChange reactivation =
            new MemberChange(userId, MembershipStatus.ACTIVE, ownerId, businessId, CLIENT_IP);

    /**
     * Verifies deactivating a member of a business with one other owner locks the owners, deactivates the member,
     * raises their authorization version and returns it.
     */
    @Test
    void deactivatesAndRaisesAuthVersion() {
        stubOwners(ownerId);
        stubDeactivated(ONE_ROW);
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        assertThat(memberRecordService.deactivate(deactivation)).hasValue(AUTH_VERSION);

        InOrder order = inOrder(membershipRepo, appUserRepo);
        order.verify(membershipRepo).lockByRole(OWNER, ACTIVE, businessId);
        order.verify(membershipRepo).changeStatus(DEACTIVATED, NOW, ACTIVE, userId, businessId);
        order.verify(appUserRepo).raiseAuthVersion(userId, NOW);
        order.verify(appUserRepo).findAuthVersionById(userId);
        verify(membershipRepo, never()).findStatus(any(), any());
    }

    /**
     * Verifies an owner can be deactivated while another active owner remains.
     */
    @Test
    void deactivatesOwnerWhenAnotherRemains() {
        stubOwners(ownerId, userId);
        stubDeactivated(ONE_ROW);
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        assertThat(memberRecordService.deactivate(deactivation)).hasValue(AUTH_VERSION);
    }

    /**
     * Verifies the business's only active owner is refused before anything is written.
     */
    @Test
    void refusesLastOwner() {
        stubOwners(userId);

        assertCrateoFailure(() -> memberRecordService.deactivate(deactivation), AuthErrorCode.LAST_OWNER,
                DETAIL_LAST_OWNER);
        verify(membershipRepo, never()).changeStatus(any(), any(), any(), any(), any());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies deactivating a member already deactivated returns empty and raises nothing.
     */
    @Test
    void deactivatingDeactivatedMemberChangesNothing() {
        stubOwners(ownerId);
        stubDeactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.of(DEACTIVATED));

        assertThat(memberRecordService.deactivate(deactivation)).isEqualTo(OptionalLong.empty());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies deactivating a user with no membership in the business is refused as {@code COMMON_NOT_FOUND}.
     */
    @Test
    void refusesDeactivatingNonMember() {
        stubOwners(ownerId);
        stubDeactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.empty());

        assertCrateoFailure(() -> memberRecordService.deactivate(deactivation), CommonErrorCode.NOT_FOUND,
                DETAIL_MEMBER_NOT_FOUND);
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies a member with no account row, which can't happen since users are never deleted, fails loudly.
     */
    @Test
    void failsWhenMemberHasNoAccount() {
        stubOwners(ownerId);
        stubDeactivated(ONE_ROW);
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memberRecordService.deactivate(deactivation))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_MEMBER_USER_MISSING, userId));
    }

    /**
     * Verifies reactivating a deactivated member changes their status and returns {@code true}.
     */
    @Test
    void reactivatesMember() {
        stubReactivated(ONE_ROW);

        assertThat(memberRecordService.reactivate(reactivation)).isTrue();
        verify(membershipRepo, never()).findStatus(any(), any());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies reactivating a member already active returns {@code false}.
     */
    @Test
    void reactivatingActiveMemberChangesNothing() {
        stubReactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.of(ACTIVE));

        assertThat(memberRecordService.reactivate(reactivation)).isFalse();
    }

    /**
     * Verifies reactivating a user with no membership in the business is refused as {@code COMMON_NOT_FOUND}.
     */
    @Test
    void refusesReactivatingNonMember() {
        stubReactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.empty());

        assertCrateoFailure(() -> memberRecordService.reactivate(reactivation), CommonErrorCode.NOT_FOUND,
                DETAIL_MEMBER_NOT_FOUND);
    }

    /**
     * Verifies new roles lock the owners, read the held roles, replace them with the new ones on the same membership
     * and business, raise the member's authorization version and return it.
     */
    @Test
    void changesRolesAndRaisesAuthVersion() {
        stubOwners(ownerId);
        stubHeld(new HeldRole(membershipId, ikejaId, Role.SALES.name()));
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        OptionalLong authVersion = memberRecordService.changeRoles(rolesChange(new RoleReq(ikejaId, Role.MANAGER),
                new RoleReq(apapaId, Role.SALES)));

        assertThat(authVersion).hasValue(AUTH_VERSION);
        InOrder order = inOrder(membershipRepo, membershipRoleRepo, appUserRepo);
        order.verify(membershipRepo).lockByRole(OWNER, ACTIVE, businessId);
        order.verify(membershipRoleRepo).findHeld(userId, businessId);
        order.verify(membershipRoleRepo).deleteByMembership(membershipId, businessId);
        order.verify(membershipRoleRepo).saveAll(savedRoles.capture());
        order.verify(appUserRepo).raiseAuthVersion(userId, NOW);
        order.verify(appUserRepo).findAuthVersionById(userId);
        assertThat(savedRoles.getValue())
                .extracting(MembershipRole::getMembershipId, MembershipRole::getBusinessId,
                        MembershipRole::getLocationId, MembershipRole::getRole)
                .containsExactly(tuple(membershipId, businessId, ikejaId, Role.MANAGER),
                        tuple(membershipId, businessId, apapaId, Role.SALES));
    }

    /**
     * Verifies roles equal to the held ones, listed in another order, return empty and write nothing.
     */
    @Test
    void sameRolesInAnyOrderChangeNothing() {
        stubOwners(ownerId);
        stubHeld(new HeldRole(membershipId, ikejaId, Role.MANAGER.name()),
                new HeldRole(membershipId, apapaId, Role.SALES.name()));

        OptionalLong authVersion = memberRecordService.changeRoles(rolesChange(new RoleReq(apapaId, Role.SALES),
                new RoleReq(ikejaId, Role.MANAGER)));

        assertThat(authVersion).isEqualTo(OptionalLong.empty());
        verify(membershipRoleRepo, never()).deleteByMembership(any(), any());
        verify(membershipRoleRepo, never()).saveAll(anyList());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies new roles for a user with no membership in the business are refused as {@code COMMON_NOT_FOUND}.
     */
    @Test
    void refusesChangingNonMembersRoles() {
        stubOwners(ownerId);
        stubHeld();

        assertCrateoFailure(() -> memberRecordService.changeRoles(rolesChange(new RoleReq(ikejaId, Role.SALES))),
                CommonErrorCode.NOT_FOUND, DETAIL_MEMBER_NOT_FOUND);
        verify(membershipRoleRepo, never()).deleteByMembership(any(), any());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies roles without {@code OWNER} for the business's only active owner are refused before anything is
     * written.
     */
    @Test
    void refusesDemotingLastOwner() {
        stubOwners(userId);
        stubHeld(new HeldRole(membershipId, ALL_LOCATIONS_ID, OWNER));

        assertCrateoFailure(() -> memberRecordService.changeRoles(rolesChange(new RoleReq(ikejaId, Role.SALES))),
                AuthErrorCode.LAST_OWNER, DETAIL_LAST_OWNER_DEMOTED);
        verify(membershipRoleRepo, never()).deleteByMembership(any(), any());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies an owner can stop being one while another active owner remains.
     */
    @Test
    void demotesOwnerWhenAnotherRemains() {
        stubOwners(ownerId, userId);
        stubHeld(new HeldRole(membershipId, ALL_LOCATIONS_ID, OWNER));
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        assertThat(memberRecordService.changeRoles(rolesChange(new RoleReq(ikejaId, Role.SALES))))
                .hasValue(AUTH_VERSION);
    }

    /**
     * Verifies a member made an owner gets {@code OWNER} at every location in place of their location roles.
     */
    @Test
    void promotesToOwner() {
        stubOwners(ownerId);
        stubHeld(new HeldRole(membershipId, ikejaId, Role.SALES.name()));
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        assertThat(memberRecordService.changeRoles(rolesChange(new RoleReq(null, Role.OWNER))))
                .hasValue(AUTH_VERSION);
        verify(membershipRoleRepo).saveAll(savedRoles.capture());
        assertThat(savedRoles.getValue())
                .extracting(MembershipRole::getLocationId, MembershipRole::getRole)
                .containsExactly(tuple(ALL_LOCATIONS_ID, Role.OWNER));
    }

    /**
     * Builds the change giving the test's member {@code roles}.
     *
     * @param roles the new roles
     * @return the change
     */
    private MemberRolesChange rolesChange(RoleReq... roles) {
        return new MemberRolesChange(userId, List.of(roles), ownerId, businessId, CLIENT_IP);
    }

    /**
     * Stubs the roles the test's member holds in the business.
     *
     * @param held the held roles; none for a non-member
     */
    private void stubHeld(HeldRole... held) {
        when(membershipRoleRepo.findHeld(userId, businessId)).thenReturn(List.of(held));
    }

    /**
     * Stubs the business's locked active owners as memberships of {@code owners}.
     *
     * @param owners the owners' user IDs
     */
    private void stubOwners(UUID... owners) {
        List<Membership> memberships = Arrays.stream(owners)
                .map(owner -> new Membership(Ids.newId(), businessId, owner, NOW))
                .toList();
        when(membershipRepo.lockByRole(OWNER, ACTIVE, businessId)).thenReturn(memberships);
    }

    /**
     * Stubs the change from {@code ACTIVE} to {@code DEACTIVATED} to change {@code rows} rows.
     *
     * @param rows the rows changed
     */
    private void stubDeactivated(int rows) {
        when(membershipRepo.changeStatus(DEACTIVATED, NOW, ACTIVE, userId, businessId)).thenReturn(rows);
    }

    /**
     * Stubs the change from {@code DEACTIVATED} to {@code ACTIVE} to change {@code rows} rows.
     *
     * @param rows the rows changed
     */
    private void stubReactivated(int rows) {
        when(membershipRepo.changeStatus(ACTIVE, NOW, DEACTIVATED, userId, businessId)).thenReturn(rows);
    }
}
