package com.crateo.auth.core.service.impl.invite;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.model.invite.InviteListQuery;
import com.crateo.auth.core.model.invite.InviteRoleRow;
import com.crateo.auth.core.model.invite.InviteRow;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.auth.core.service.invite.InviteQueryService;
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
 * Reads a page of invites, then the roles they grant, in one read-only transaction: two queries on one connection.
 */
@Service
public class InviteQueryServiceImpl implements InviteQueryService {

    private final InvitationRepo invitationRepo;
    private final InvitationRoleRepo invitationRoleRepo;

    /**
     * Creates the service.
     *
     * @param invitationRepo     reads the page of invites
     * @param invitationRoleRepo reads their roles
     */
    public InviteQueryServiceImpl(InvitationRepo invitationRepo, InvitationRoleRepo invitationRoleRepo) {
        this.invitationRepo = invitationRepo;
        this.invitationRoleRepo = invitationRoleRepo;
    }

    @Override
    @AuthTransactional(readOnly = true)
    public CursorPage<ListedInvite> list(InviteListQuery query) {
        String statusName = Enums.nameOrNull(query.status());
        IdRange range = IdCursors.bounds(query.pageRequest());
        List<InviteRow> fetched = invitationRepo.findPage(IdCursors.sort(query.pageRequest()),
                Limit.of(query.pageRequest().fetchSize()), range.lower(), range.upper(), statusName,
                query.businessId());
        CursorPage<InviteRow> rows = IdCursors.page(fetched, query.pageRequest(), InviteRow::inviteId);
        if (CollectionUtils.isEmpty(rows.items())) {
            return CursorPage.empty();
        }
        List<UUID> inviteIds = rows.items().stream().map(InviteRow::inviteId).toList();
        Map<UUID, List<InviteRoleRow>> roles = invitationRoleRepo.findByInvitations(query.businessId(), inviteIds)
                .stream()
                .sorted(Comparator.comparing(InviteRoleRow::locationId))
                .collect(Collectors.groupingBy(InviteRoleRow::invitationId));
        List<ListedInvite> invites = rows.items().stream()
                .map(row -> new ListedInvite(row, roles.getOrDefault(row.inviteId(), List.of())))
                .toList();
        return CursorPage.of(invites, rows.nextCursor());
    }
}
