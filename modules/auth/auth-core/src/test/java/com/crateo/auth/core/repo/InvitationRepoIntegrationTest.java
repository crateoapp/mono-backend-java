package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.InvitedRole;
import com.crateo.auth.core.model.PendingInvite;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code InvitationRepo}'s updates and pending lookup, and {@code InvitationRoleRepo}'s role projection, against
 * the real auth schema in the scope each caller uses, and reads saved invites and their roles back.
 */
@Tag(INTEGRATION)
class InvitationRepoIntegrationTest {

    private static final String INVITER_EMAIL = "owner@example.com";
    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final int ONE_ROW = 1;
    private static final Duration STEP = Duration.ofSeconds(1);

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final InvitationRepo invitationRepo = moduleDatabase.repository(InvitationRepo.class);
    private final InvitationRoleRepo invitationRoleRepo = moduleDatabase.repository(InvitationRoleRepo.class);

    private final UUID invitedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();

    /**
     * Empties the auth tables and saves the inviting user every invite references.
     */
    @BeforeEach
    void seedInviter() {
        moduleDatabase.deleteAll();
        moduleDatabase.persist(new AppUser(invitedBy, NOW, identity(INVITER_EMAIL), PASSWORD_HASH));
    }

    /**
     * {@code replacePending} marks only the business's pending invite for the email {@code REPLACED}, bumping its
     * update time and version, and leaves other emails, other businesses and already-replaced invites alone.
     */
    @Test
    void replacePendingReplacesOnlyTheMatchingInvite() {
        UUID pending = saveInvite(EMAIL, businessId);
        UUID otherEmail = saveInvite(OTHER_EMAIL, businessId);
        UUID otherBusiness = saveInvite(EMAIL, otherBusinessId);
        Instant later = NOW.plus(STEP);

        int replaced = replacePending(later);
        int again = replacePending(later.plus(STEP));

        assertThat(replaced).isEqualTo(ONE_ROW);
        assertThat(again).isEqualTo(NO_ROWS_CHANGED);
        Invitation invitation = read(pending);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.REPLACED);
        assertThat(invitation.getUpdatedAt()).isEqualTo(later);
        assertThat(invitation.getVersion()).isOne();
        assertThat(read(otherEmail).getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(read(otherBusiness).getStatus()).isEqualTo(InvitationStatus.PENDING);
    }

    /**
     * {@code changeStatus} changes the business's invite only from the given status, bumping its update time and
     * version, and leaves it alone for another business or once the status moved on.
     */
    @Test
    void changeStatusMovesOnlyMatchingInvite() {
        UUID inviteId = saveInvite(EMAIL, businessId);
        Instant later = NOW.plus(STEP);

        int otherBusiness = revoke(inviteId, otherBusinessId, later);
        int revoked = revoke(inviteId, businessId, later);
        int again = revoke(inviteId, businessId, later.plus(STEP));

        assertThat(otherBusiness).isEqualTo(NO_ROWS_CHANGED);
        assertThat(revoked).isEqualTo(ONE_ROW);
        assertThat(again).isEqualTo(NO_ROWS_CHANGED);
        Invitation invitation = read(inviteId);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.REVOKED);
        assertThat(invitation.getUpdatedAt()).isEqualTo(later);
        assertThat(invitation.getVersion()).isOne();
    }

    /**
     * {@code findPending} projects a pending invite's ID, business and email, and is empty once it is revoked or for
     * an unknown invite.
     */
    @Test
    void findPendingReadsOnlyPendingInvite() {
        UUID inviteId = saveInvite(EMAIL, businessId);

        Optional<PendingInvite> pending = findPending(inviteId);
        revoke(inviteId, businessId, NOW.plus(STEP));

        assertThat(pending).contains(new PendingInvite(inviteId, businessId, EMAIL));
        assertThat(findPending(inviteId)).isEmpty();
        assertThat(findPending(Ids.newId())).isEmpty();
    }

    /**
     * {@code InvitationRoleRepo.findByInvitationId} projects the location and role name of the invite's roles only.
     */
    @Test
    void findByInvitationIdProjectsOnlyTheInvitesRoles() {
        UUID inviteId = saveInvite(EMAIL, businessId);
        UUID otherInviteId = saveInvite(OTHER_EMAIL, businessId);
        UUID ikejaId = Ids.newId();
        UUID lekkiId = Ids.newId();
        moduleDatabase.persist(new InvitationRole(Ids.newId(), Role.SALES, businessId, ikejaId, inviteId),
                new InvitationRole(Ids.newId(), Role.MANAGER, businessId, lekkiId, inviteId),
                new InvitationRole(Ids.newId(), Role.SALES, businessId, ikejaId, otherInviteId));

        List<InvitedRole> roles =
                moduleDatabase.inTransaction(() -> invitationRoleRepo.findByInvitationId(inviteId));

        assertThat(roles).containsExactlyInAnyOrder(new InvitedRole(ikejaId, Role.SALES.name()),
                new InvitedRole(lekkiId, Role.MANAGER.name()));
    }

    /**
     * The saved invite and role read back through the entities with every column as written.
     */
    @Test
    void savedInviteAndRoleReadBack() {
        UUID inviteId = saveInvite(EMAIL, businessId);
        UUID roleId = Ids.newId();
        moduleDatabase.persist(new InvitationRole(roleId, Role.ACCOUNTANT, businessId, ALL_LOCATIONS_ID, inviteId));

        Invitation invitation = read(inviteId);
        InvitationRole role = moduleDatabase.inTransaction(() -> moduleDatabase.find(InvitationRole.class, roleId));

        assertThat(invitation.getEmail()).isEqualTo(EMAIL);
        assertThat(invitation.getInvitedBy()).isEqualTo(invitedBy);
        assertThat(invitation.getBusinessId()).isEqualTo(businessId);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.getCreatedAt()).isEqualTo(NOW);
        assertThat(invitation.getUpdatedAt()).isEqualTo(NOW);
        assertThat(invitation.getVersion()).isZero();
        assertThat(role.getInvitationId()).isEqualTo(inviteId);
        assertThat(role.getBusinessId()).isEqualTo(businessId);
        assertThat(role.getLocationId()).isEqualTo(ALL_LOCATIONS_ID);
        assertThat(role.getRole()).isEqualTo(Role.ACCOUNTANT);
    }

    /**
     * Runs {@code replacePending} for {@code EMAIL} in the business's tenant scope.
     *
     * @param now the update time
     * @return the rows changed
     */
    private int replacePending(Instant now) {
        return moduleDatabase.inTransaction(TenantId.of(businessId), () -> invitationRepo.replacePending(now, EMAIL,
                InvitationStatus.PENDING.name(), InvitationStatus.REPLACED.name(), businessId));
    }

    /**
     * Runs {@code changeStatus} from {@code PENDING} to {@code REVOKED} for {@code inviteId} in {@code business}, in
     * the business's tenant scope as {@code InviteService} calls it.
     *
     * @param inviteId the invite
     * @param business the business the revoker acts for
     * @param now      the update time
     * @return the rows changed
     */
    private int revoke(UUID inviteId, UUID business, Instant now) {
        return moduleDatabase.inTransaction(TenantId.of(business), () -> invitationRepo.changeStatus(
                InvitationStatus.REVOKED.name(), now, InvitationStatus.PENDING.name(), inviteId, business));
    }

    /**
     * Runs {@code findPending} for {@code inviteId} in the system scope, as {@code InviteAcceptService} calls it.
     *
     * @param inviteId the invite
     * @return the pending invite, or empty
     */
    private Optional<PendingInvite> findPending(UUID inviteId) {
        return moduleDatabase.inTransaction(
                () -> invitationRepo.findPending(inviteId, InvitationStatus.PENDING.name()));
    }

    /**
     * Saves a pending invite of {@code email} to {@code business}.
     *
     * @param email    the invitee's address
     * @param business the business
     * @return the invite's ID
     */
    private UUID saveInvite(String email, UUID business) {
        UUID id = Ids.newId();
        moduleDatabase.persist(new Invitation(id, NOW, email, invitedBy, business));
        return id;
    }

    /**
     * Reads invite {@code id} back.
     *
     * @param id the invite
     * @return the invite
     */
    private Invitation read(UUID id) {
        return moduleDatabase.inTransaction(() -> invitationRepo.findById(id).orElseThrow());
    }
}
