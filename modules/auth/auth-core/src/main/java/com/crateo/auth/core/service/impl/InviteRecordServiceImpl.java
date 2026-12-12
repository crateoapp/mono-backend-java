package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.UserConstants.ALL_LOCATIONS_ID;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.auth.core.service.InviteRecordService;
import com.crateo.platform.contracts.id.Ids;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The {@code InviteRecordService} implementation; its behaviour, constraints and method documentation live on the
 * interface. The invite is flushed before its roles, since their foreign key references it by a plain ID column that
 * Hibernate's insert ordering doesn't see.
 */
@Service
public class InviteRecordServiceImpl implements InviteRecordService {

    private final Clock clock;
    private final InvitationRepo invitationRepo;
    private final InvitationRoleRepo invitationRoleRepo;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each row
     * @param invitationRepo     the invite rows
     * @param invitationRoleRepo the invite role rows
     */
    public InviteRecordServiceImpl(Clock clock, InvitationRepo invitationRepo, InvitationRoleRepo invitationRoleRepo) {
        this.clock = clock;
        this.invitationRepo = invitationRepo;
        this.invitationRoleRepo = invitationRoleRepo;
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
}
