package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.crateo.auth.core.dto.request.InviteRoleReq;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/**
 * Unit tests for {@code InviteRecordServiceImpl} with the repositories mocked: the pending invite it replaces, the
 * invite it flushes before its roles, and where a role with no location is stored.
 */
class InviteRecordServiceImplTest {

    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final InvitationRoleRepo invitationRoleRepo = mock(InvitationRoleRepo.class);
    private final InviteRecordServiceImpl inviteRecordService =
            new InviteRecordServiceImpl(CLOCK, invitationRepo, invitationRoleRepo);

    private final UUID invitedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final UUID apapaId = Ids.newId();

    /**
     * Verifies {@code create} replaces the email's pending invite, flushes the new pending invite, then saves one role
     * per entry at its location, and returns the invite's ID.
     */
    @Test
    @SuppressWarnings("unchecked")
    void replacesPendingThenWritesInviteAndRoles() {
        NewInvite newInvite = newInvite(List.of(new InviteRoleReq(ikejaId, Role.MANAGER),
                new InviteRoleReq(apapaId, Role.SALES)));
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
        inviteRecordService.create(newInvite(List.of(new InviteRoleReq(null, Role.ACCOUNTANT))));

        ArgumentCaptor<List<InvitationRole>> roles = ArgumentCaptor.forClass(List.class);
        verify(invitationRoleRepo).saveAll(roles.capture());
        assertThat(roles.getValue()).singleElement().satisfies(role -> {
            assertThat(role.getLocationId()).isEqualTo(ALL_LOCATIONS_ID);
            assertThat(role.getRole()).isEqualTo(Role.ACCOUNTANT);
        });
    }

    /**
     * Builds an invite of {@code EMAIL} to the test's business giving {@code roles}.
     *
     * @param roles the roles
     * @return the invite
     */
    private NewInvite newInvite(List<InviteRoleReq> roles) {
        return new NewInvite(EMAIL, roles, CLIENT_IP, invitedBy, FIRST_NAME, businessId);
    }
}
