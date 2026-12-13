package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_LAST_OWNER;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_LAST_OWNER_DEMOTED;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_MEMBER_NOT_FOUND;
import static com.crateo.auth.core.constant.member.MemberConstants.MSG_MEMBER_USER_MISSING;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.config.AuthTransactional;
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
import com.crateo.auth.core.service.member.MemberRecordService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

/**
 * The {@code MemberRecordService} implementation; its behaviour, constraints and method documentation live on the
 * interface. A write that can remove an owner locks the active owners first, so such writes run one at a time.
 * {@code changeRoles} deletes the old roles at once, before the new ones are flushed, so a kept location never meets
 * its old row in the unique index.
 */
@Service
public class MemberRecordServiceImpl implements MemberRecordService {

    private final Clock clock;
    private final AppUserRepo appUserRepo;
    private final MembershipRepo membershipRepo;
    private final MembershipRoleRepo membershipRoleRepo;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each change
     * @param appUserRepo        raises the authorization version
     * @param membershipRepo     locks the owners and changes the membership
     * @param membershipRoleRepo reads and replaces the member's roles
     */
    public MemberRecordServiceImpl(
            Clock clock,
            AppUserRepo appUserRepo,
            MembershipRepo membershipRepo,
            MembershipRoleRepo membershipRoleRepo
    ) {
        this.clock = clock;
        this.appUserRepo = appUserRepo;
        this.membershipRepo = membershipRepo;
        this.membershipRoleRepo = membershipRoleRepo;
    }

    @Override
    @AuthTransactional
    public OptionalLong deactivate(MemberChange change) {
        Set<UUID> ownerIds = lockActiveOwnerIds(change.businessId());
        if (isLastOwner(ownerIds, change.userId())) {
            throw new CrateoException(AuthErrorCode.LAST_OWNER, DETAIL_LAST_OWNER);
        }
        Instant now = clock.instant();
        if (!changeStatus(change, MembershipStatus.ACTIVE, now)) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(raiseAuthVersion(change.userId(), now));
    }

    @Override
    @AuthTransactional
    public boolean reactivate(MemberChange change) {
        return changeStatus(change, MembershipStatus.DEACTIVATED, clock.instant());
    }

    @Override
    @AuthTransactional
    public OptionalLong changeRoles(MemberRolesChange change) {
        Set<UUID> ownerIds = lockActiveOwnerIds(change.businessId());
        List<HeldRole> held = membershipRoleRepo.findHeld(change.userId(), change.businessId());
        if (CollectionUtils.isEmpty(held)) {
            throw new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL_MEMBER_NOT_FOUND);
        }
        Map<UUID, Role> requested = change.roles().stream()
                .collect(Collectors.toMap(RoleReq::storedLocationId, RoleReq::role));
        Map<UUID, Role> current = held.stream().collect(Collectors.toMap(HeldRole::locationId, HeldRole::role));
        if (requested.equals(current)) {
            return OptionalLong.empty();
        }
        if (!requested.containsValue(Role.OWNER) && isLastOwner(ownerIds, change.userId())) {
            throw new CrateoException(AuthErrorCode.LAST_OWNER, DETAIL_LAST_OWNER_DEMOTED);
        }
        UUID membershipId = held.getFirst().membershipId();
        membershipRoleRepo.deleteByMembership(membershipId, change.businessId());
        membershipRoleRepo.saveAll(change.roles().stream()
                .map(role -> new MembershipRole(Ids.newId(), membershipId, change.businessId(),
                        role.storedLocationId(), role.role()))
                .toList());
        return OptionalLong.of(raiseAuthVersion(change.userId(), clock.instant()));
    }

    /**
     * Locks the business's active owners' memberships until commit and returns their users.
     *
     * @param businessId the business
     * @return the active owners' user IDs
     */
    private Set<UUID> lockActiveOwnerIds(UUID businessId) {
        return membershipRepo.lockByRole(Role.OWNER.name(), MembershipStatus.ACTIVE.name(), businessId).stream()
                .map(Membership::getUserId)
                .collect(Collectors.toSet());
    }

    /**
     * Tells whether {@code userId} is the business's only active owner. Another owner's change never trips it.
     *
     * @param ownerIds the business's active owners
     * @param userId   the member being changed
     * @return {@code true} when {@code userId} is the only one
     */
    private static boolean isLastOwner(Set<UUID> ownerIds, UUID userId) {
        return ownerIds.size() == 1 && ownerIds.contains(userId);
    }

    /**
     * Raises the user's authorization version and reads the new value.
     *
     * @param userId the user
     * @param now    the change time
     * @return the new authorization version
     * @throws IllegalStateException when the user has no account, which means a bug
     */
    private long raiseAuthVersion(UUID userId, Instant now) {
        appUserRepo.raiseAuthVersion(userId, now);
        return appUserRepo.findAuthVersionById(userId)
                .orElseThrow(() -> new IllegalStateException(String.format(MSG_MEMBER_USER_MISSING, userId)));
    }

    /**
     * Changes the membership from {@code from} to {@code change}'s status; when no row changes, tells a member who
     * already has that status apart from a non-member.
     *
     * @param change the member, business and new status
     * @param from   the status the change starts from
     * @param now    the change time
     * @return {@code true} when the status changed, {@code false} when it already was the new one
     * @throws CrateoException with {@code COMMON_NOT_FOUND} when the user isn't a member of the business
     */
    private boolean changeStatus(MemberChange change, MembershipStatus from, Instant now) {
        int changed = membershipRepo.changeStatus(change.status().name(), now, from.name(), change.userId(),
                change.businessId());
        if (changed != NO_ROWS_CHANGED) {
            return true;
        }
        if (membershipRepo.findStatus(change.userId(), change.businessId()).isEmpty()) {
            throw new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL_MEMBER_NOT_FOUND);
        }
        return false;
    }
}
