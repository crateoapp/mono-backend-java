package com.crateo.auth.core.service.impl.invite;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_INVITE_NOT_PENDING;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.invite.AccountSetup;
import com.crateo.auth.core.model.invite.InvitedRole;
import com.crateo.auth.core.model.invite.NewInvite;
import com.crateo.auth.core.model.invite.PendingInvite;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/**
 * Unit tests for {@code InviteRecordServiceImpl} with the repositories mocked: creating replaces the email's pending
 * invite and stores the new one with its roles; accepting marks the invite accepted first, sets up or creates the
 * account where needed, then writes the membership with a copy of the invite's roles.
 */
class InviteRecordServiceImplTest {

    private static final int ONE_ROW = 1;

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final InvitationRoleRepo invitationRoleRepo = mock(InvitationRoleRepo.class);
    private final MembershipRoleRepo membershipRoleRepo = mock(MembershipRoleRepo.class);
    private final InviteRecordServiceImpl inviteRecordService = new InviteRecordServiceImpl(CLOCK, appUserRepo,
            invitationRepo, membershipRepo, invitationRoleRepo, membershipRoleRepo);

    private final UUID invitedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final UUID apapaId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final PendingInvite invite = new PendingInvite(Ids.newId(), businessId, EMAIL);
    private final AccountSetup accountSetup =
            new AccountSetup(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL), PASSWORD_HASH);

    /**
     * Verifies {@code create} replaces the email's pending invite, flushes the new pending invite, then saves one role
     * per entry at its location, and returns the invite's ID.
     */
    @Test
    @SuppressWarnings("unchecked")
    void replacesPendingThenWritesInviteAndRoles() {
        NewInvite newInvite = newInvite(List.of(new RoleReq(ikejaId, Role.MANAGER),
                new RoleReq(apapaId, Role.SALES)));
        InOrder inOrder = inOrder(invitationRepo, invitationRoleRepo);

        UUID inviteId = inviteRecordService.create(newInvite);

        ArgumentCaptor<Invitation> invitation = ArgumentCaptor.forClass(Invitation.class);
        ArgumentCaptor<List<InvitationRole>> roles = ArgumentCaptor.forClass(List.class);
        inOrder.verify(invitationRepo).replacePending(NOW, EMAIL, InvitationStatus.PENDING.name(),
                InvitationStatus.REPLACED.name(), businessId);
        inOrder.verify(invitationRepo).saveAndFlush(invitation.capture());
        inOrder.verify(invitationRoleRepo).saveAll(roles.capture());
        assertThat(inviteId).isEqualTo(invitation.getValue().getId());
        assertThat(invitation.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(invitation.getValue().getInvitedBy()).isEqualTo(invitedBy);
        assertThat(invitation.getValue().getBusinessId()).isEqualTo(businessId);
        assertThat(invitation.getValue().getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(roles.getValue())
                .extracting(InvitationRole::getLocationId, InvitationRole::getRole)
                .containsExactly(tuple(ikejaId, Role.MANAGER), tuple(apapaId, Role.SALES));
        assertThat(roles.getValue()).allSatisfy(role -> {
            assertThat(role.getInvitationId()).isEqualTo(inviteId);
            assertThat(role.getBusinessId()).isEqualTo(businessId);
        });
    }

    /**
     * Verifies a role with no location is stored at {@code ALL_LOCATIONS_ID}.
     */
    @Test
    @SuppressWarnings("unchecked")
    void storesBusinessWideRoleAtAllLocations() {
        inviteRecordService.create(newInvite(List.of(new RoleReq(null, Role.ACCOUNTANT))));

        ArgumentCaptor<List<InvitationRole>> roles = ArgumentCaptor.forClass(List.class);
        verify(invitationRoleRepo).saveAll(roles.capture());
        assertThat(roles.getValue()).singleElement().satisfies(role -> {
            assertThat(role.getLocationId()).isEqualTo(ALL_LOCATIONS_ID);
            assertThat(role.getRole()).isEqualTo(Role.ACCOUNTANT);
        });
    }

    /**
     * Verifies {@code acceptAsMember} marks the invite accepted, then writes the verified user's membership with the
     * invite's roles, changing nothing on the user.
     */
    @Test
    void acceptAsMemberMarksAcceptedThenJoins() {
        stubAcceptAndRoles();

        UUID joined = inviteRecordService.acceptAsMember(invite, userId);

        assertThat(joined).isEqualTo(userId);
        InOrder order = inOrder(invitationRepo, membershipRepo);
        order.verify(invitationRepo).changeStatus(InvitationStatus.ACCEPTED.name(), NOW,
                InvitationStatus.PENDING.name(), invite.inviteId(), businessId);
        order.verify(membershipRepo).saveAndFlush(any());
        assertJoined(userId);
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies {@code acceptAsUnverifiedUser} marks the invite accepted, replaces the unverified user's names and
     * password, which also verifies the email, then writes the membership.
     */
    @Test
    void acceptAsUnverifiedUserReplacesTheAccountThenJoins() {
        stubAcceptAndRoles();

        UUID joined = inviteRecordService.acceptAsUnverifiedUser(userId, invite, accountSetup);

        assertThat(joined).isEqualTo(userId);
        InOrder order = inOrder(invitationRepo, appUserRepo, membershipRepo);
        order.verify(invitationRepo).changeStatus(InvitationStatus.ACCEPTED.name(), NOW,
                InvitationStatus.PENDING.name(), invite.inviteId(), businessId);
        order.verify(appUserRepo).replaceUnverified(NOW, userId, LAST_NAME, FIRST_NAME, PASSWORD_HASH, OTHER_NAMES);
        order.verify(membershipRepo).saveAndFlush(any());
        assertJoined(userId);
    }

    /**
     * Verifies {@code acceptAsNewUser} marks the invite accepted, creates the user from the setup with the email
     * already verified, then writes the membership, and returns the new user's ID.
     */
    @Test
    void acceptAsNewUserCreatesAVerifiedUserThenJoins() {
        stubAcceptAndRoles();

        UUID joined = inviteRecordService.acceptAsNewUser(invite, accountSetup);

        ArgumentCaptor<AppUser> created = ArgumentCaptor.forClass(AppUser.class);
        InOrder order = inOrder(invitationRepo, appUserRepo, membershipRepo);
        order.verify(invitationRepo).changeStatus(InvitationStatus.ACCEPTED.name(), NOW,
                InvitationStatus.PENDING.name(), invite.inviteId(), businessId);
        order.verify(appUserRepo).saveAndFlush(created.capture());
        order.verify(membershipRepo).saveAndFlush(any());
        AppUser appUser = created.getValue();
        assertThat(joined).isEqualTo(appUser.getId());
        assertThat(appUser.getEmail()).isEqualTo(EMAIL);
        assertThat(appUser.getFirstName()).isEqualTo(FIRST_NAME);
        assertThat(appUser.getLastName()).isEqualTo(LAST_NAME);
        assertThat(appUser.getOtherNames()).isEqualTo(OTHER_NAMES);
        assertThat(appUser.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        assertThat(appUser.getEmailVerifiedAt()).isEqualTo(NOW);
        assertJoined(joined);
        verify(appUserRepo, never()).markEmailVerified(any(), any());
    }

    /**
     * Verifies an invite no longer pending is refused with {@code AUTH_INVITE_NOT_PENDING} before the account or
     * membership is touched.
     */
    @Test
    void refusesAnInviteNoLongerPending() {
        when(invitationRepo.changeStatus(InvitationStatus.ACCEPTED.name(), NOW, InvitationStatus.PENDING.name(),
                invite.inviteId(), businessId)).thenReturn(NO_ROWS_CHANGED);

        assertCrateoFailure(() -> inviteRecordService.acceptAsNewUser(invite, accountSetup),
                AuthErrorCode.INVITE_NOT_PENDING, DETAIL_INVITE_NOT_PENDING);
        verifyNoInteractions(appUserRepo, membershipRepo, membershipRoleRepo);
    }

    /**
     * Makes the invite's status change succeed and its roles read as a manager at Ikeja and an accountant everywhere.
     */
    private void stubAcceptAndRoles() {
        when(invitationRepo.changeStatus(InvitationStatus.ACCEPTED.name(), NOW, InvitationStatus.PENDING.name(),
                invite.inviteId(), businessId)).thenReturn(ONE_ROW);
        when(invitationRoleRepo.findByInvitationId(invite.inviteId())).thenReturn(List.of(
                new InvitedRole(ikejaId, Role.MANAGER.name()),
                new InvitedRole(ALL_LOCATIONS_ID, Role.ACCOUNTANT.name())));
    }

    /**
     * Asserts {@code joinedUserId} got an active membership of the invite's business, created now, holding a copy of
     * each invite role.
     *
     * @param joinedUserId the user expected to have joined
     */
    @SuppressWarnings("unchecked")
    private void assertJoined(UUID joinedUserId) {
        ArgumentCaptor<Membership> membership = ArgumentCaptor.forClass(Membership.class);
        ArgumentCaptor<List<MembershipRole>> roles = ArgumentCaptor.forClass(List.class);
        verify(membershipRepo).saveAndFlush(membership.capture());
        verify(membershipRoleRepo).saveAll(roles.capture());
        assertThat(membership.getValue().getUserId()).isEqualTo(joinedUserId);
        assertThat(membership.getValue().getBusinessId()).isEqualTo(businessId);
        assertThat(membership.getValue().getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membership.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(roles.getValue())
                .extracting(MembershipRole::getMembershipId, MembershipRole::getBusinessId,
                        MembershipRole::getLocationId, MembershipRole::getRole)
                .containsExactly(
                        tuple(membership.getValue().getId(), businessId, ikejaId, Role.MANAGER),
                        tuple(membership.getValue().getId(), businessId, ALL_LOCATIONS_ID, Role.ACCOUNTANT));
    }

    /**
     * Builds an invite of {@code EMAIL} to the test's business giving {@code roles}.
     *
     * @param roles the roles
     * @return the invite
     */
    private NewInvite newInvite(List<RoleReq> roles) {
        return new NewInvite(EMAIL, roles, CLIENT_IP, invitedBy, FIRST_NAME, businessId);
    }
}
