package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.MemberConstants.DETAIL_LAST_OWNER;
import static com.crateo.auth.core.constant.MemberConstants.DETAIL_MEMBER_NOT_FOUND;
import static com.crateo.auth.core.constant.MemberConstants.MSG_MEMBER_USER_MISSING;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MemberChange;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.MemberRecordService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * The {@code MemberRecordService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class MemberRecordServiceImpl implements MemberRecordService {

    private final Clock clock;
    private final AppUserRepo appUserRepo;
    private final MembershipRepo membershipRepo;

    /**
     * Creates the service.
     *
     * @param clock          the clock that stamps each change
     * @param appUserRepo    raises the authorization version
     * @param membershipRepo locks the owners and changes the membership
     */
    public MemberRecordServiceImpl(Clock clock, AppUserRepo appUserRepo, MembershipRepo membershipRepo) {
        this.clock = clock;
        this.appUserRepo = appUserRepo;
        this.membershipRepo = membershipRepo;
    }

    @Override
    @AuthTransactional
    public OptionalLong deactivate(MemberChange change) {
        Set<UUID> ownerIds = membershipRepo.lockByRole(Role.OWNER.name(), MembershipStatus.ACTIVE.name(),
                        change.businessId()).stream()
                .map(Membership::getUserId)
                .collect(Collectors.toSet());
        if (ownerIds.size() == 1 && ownerIds.contains(change.userId())) {
            throw new CrateoException(AuthErrorCode.LAST_OWNER, DETAIL_LAST_OWNER);
        }
        Instant now = clock.instant();
        if (!changeStatus(change, MembershipStatus.ACTIVE, now)) {
            return OptionalLong.empty();
        }
        appUserRepo.raiseAuthVersion(change.userId(), now);
        long authVersion = appUserRepo.findAuthVersionById(change.userId())
                .orElseThrow(() -> new IllegalStateException(String.format(MSG_MEMBER_USER_MISSING, change.userId())));
        return OptionalLong.of(authVersion);
    }

    @Override
    @AuthTransactional
    public boolean reactivate(MemberChange change) {
        return changeStatus(change, MembershipStatus.DEACTIVATED, clock.instant());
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
