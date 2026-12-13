package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.InviteConstants.DETAIL_INVITE_NOT_PENDING;
import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.AccountSetup;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.model.PendingInvite;
import com.crateo.auth.core.model.UserIdentity;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.auth.core.service.InviteRecordService;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The {@code InviteRecordService} implementation; its behaviour, constraints and method documentation live on the
 * interface. Parent rows are flushed before their children, whose foreign keys Hibernate's insert ordering doesn't see.
 */
@Service
public class InviteRecordServiceImpl implements InviteRecordService {

    private final Clock clock;
    private final AppUserRepo appUserRepo;
    private final InvitationRepo invitationRepo;
    private final MembershipRepo membershipRepo;
    private final InvitationRoleRepo invitationRoleRepo;
    private final MembershipRoleRepo membershipRoleRepo;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each row
     * @param appUserRepo        the user rows
     * @param invitationRepo     the invite rows
     * @param membershipRepo     the membership rows
     * @param invitationRoleRepo the invite role rows
     * @param membershipRoleRepo the membership role rows
     */
    public InviteRecordServiceImpl(
            Clock clock,
            AppUserRepo appUserRepo,
            InvitationRepo invitationRepo,
            MembershipRepo membershipRepo,
            InvitationRoleRepo invitationRoleRepo,
            MembershipRoleRepo membershipRoleRepo
    ) {
        this.clock = clock;
        this.appUserRepo = appUserRepo;
        this.invitationRepo = invitationRepo;
        this.membershipRepo = membershipRepo;
        this.invitationRoleRepo = invitationRoleRepo;
        this.membershipRoleRepo = membershipRoleRepo;
    }

    @Override
    @AuthTransactional
    public UUID create(NewInvite newInvite) {
        Instant now = clock.instant();
        invitationRepo.replacePending(now, newInvite.email(), InvitationStatus.PENDING.name(),
                InvitationStatus.REPLACED.name(), newInvite.businessId());
        UUID invitationId = Ids.newId();
        invitationRepo.saveAndFlush(new Invitation(invitationId, now, newInvite.email(), newInvite.invitedBy(),
                newInvite.businessId()));
        invitationRoleRepo.saveAll(newInvite.roles().stream()
                .map(role -> new InvitationRole(Ids.newId(), role.role(), newInvite.businessId(),
                        Objects.requireNonNullElse(role.locationId(), ALL_LOCATIONS_ID), invitationId))
                .toList());
        return invitationId;
    }

    @Override
    @AuthTransactional
    public UUID acceptAsMember(PendingInvite invite, UUID userId) {
        Instant now = clock.instant();
        markAccepted(invite, now);
        join(invite, userId, now);
        return userId;
    }

    @Override
    @AuthTransactional
    public UUID acceptAsUnverifiedUser(UUID userId, PendingInvite invite, AccountSetup accountSetup) {
        Instant now = clock.instant();
        markAccepted(invite, now);
        UserIdentity identity = accountSetup.identity();
        appUserRepo.replaceUnverified(now, userId, identity.lastName(), identity.firstName(),
                accountSetup.passwordHash(), identity.otherNames());
        join(invite, userId, now);
        return userId;
    }

    @Override
    @AuthTransactional
    public UUID acceptAsNewUser(PendingInvite invite, AccountSetup accountSetup) {
        Instant now = clock.instant();
        markAccepted(invite, now);
        UUID userId = Ids.newId();
        appUserRepo.saveAndFlush(new AppUser(userId, now, accountSetup.identity(), accountSetup.passwordHash()));
        join(invite, userId, now);
        return userId;
    }

    /**
     * Changes {@code invite} from {@code PENDING} to {@code ACCEPTED}.
     *
     * @param invite the invite
     * @param now    the change time
     * @throws CrateoException with {@code AUTH_INVITE_NOT_PENDING}
     */
    private void markAccepted(PendingInvite invite, Instant now) {
        int changed = invitationRepo.changeStatus(InvitationStatus.ACCEPTED.name(), now,
                InvitationStatus.PENDING.name(), invite.inviteId(), invite.businessId());
        if (changed == NO_ROWS_CHANGED) {
            throw new CrateoException(AuthErrorCode.INVITE_NOT_PENDING, DETAIL_INVITE_NOT_PENDING);
        }
    }

    /**
     * Marks {@code userId}'s email verified and writes their membership with a copy of {@code invite}'s roles.
     *
     * @param invite the accepted invite
     * @param userId the joining user
     * @param now    the creation time
     */
    private void join(PendingInvite invite, UUID userId, Instant now) {
        appUserRepo.markEmailVerified(userId, now);
        UUID membershipId = Ids.newId();
        membershipRepo.saveAndFlush(new Membership(membershipId, invite.businessId(), userId, now));
        membershipRoleRepo.saveAll(invitationRoleRepo.findByInvitationId(invite.inviteId()).stream()
                .map(role -> new MembershipRole(Ids.newId(), membershipId, invite.businessId(), role.getLocationId(),
                        role.getRole()))
                .toList());
    }
}
