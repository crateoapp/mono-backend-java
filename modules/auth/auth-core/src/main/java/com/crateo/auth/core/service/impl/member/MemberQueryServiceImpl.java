package com.crateo.auth.core.service.impl.member;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.model.member.HeldRole;
import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberListQuery;
import com.crateo.auth.core.model.member.MemberRow;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.auth.core.service.member.MemberQueryService;
import com.crateo.platform.contracts.Enums;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.core.persistence.IdCursors;
import com.crateo.platform.core.persistence.IdRange;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * Reads a page of members, then the roles of the members on it, in one read-only transaction: two queries on one
 * connection.
 */
@Service
public class MemberQueryServiceImpl implements MemberQueryService {

    private final MembershipRepo membershipRepo;
    private final MembershipRoleRepo membershipRoleRepo;

    /**
     * Creates the service.
     *
     * @param membershipRepo     reads the page of members
     * @param membershipRoleRepo reads their roles
     */
    public MemberQueryServiceImpl(MembershipRepo membershipRepo, MembershipRoleRepo membershipRoleRepo) {
        this.membershipRepo = membershipRepo;
        this.membershipRoleRepo = membershipRoleRepo;
    }

    @Override
    @AuthTransactional(readOnly = true)
    public CursorPage<ListedMember> list(MemberListQuery query) {
        String statusName = Enums.nameOrNull(query.status());
        IdRange range = IdCursors.bounds(query.pageRequest());
        List<MemberRow> fetched = membershipRepo.findPage(IdCursors.sort(query.pageRequest()),
                Limit.of(query.pageRequest().fetchSize()), range.lower(), range.upper(), statusName,
                query.businessId());
        CursorPage<MemberRow> rows = IdCursors.page(fetched, query.pageRequest(), MemberRow::membershipId);
        if (CollectionUtils.isEmpty(rows.items())) {
            return CursorPage.empty();
        }
        List<UUID> membershipIds = rows.items().stream().map(MemberRow::membershipId).toList();
        Map<UUID, List<HeldRole>> roles = membershipRoleRepo.findByMemberships(query.businessId(), membershipIds)
                .stream()
                .sorted(Comparator.comparing(HeldRole::locationId))
                .collect(Collectors.groupingBy(HeldRole::membershipId));
        List<ListedMember> members = rows.items().stream()
                .map(row -> new ListedMember(row, roles.getOrDefault(row.membershipId(), List.of())))
                .toList();
        return CursorPage.of(members, rows.nextCursor());
    }
}
