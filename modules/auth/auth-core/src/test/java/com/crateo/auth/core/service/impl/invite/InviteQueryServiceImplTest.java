package com.crateo.auth.core.service.impl.invite;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.ID_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.invite.InviteListQuery;
import com.crateo.auth.core.model.invite.InviteRoleRow;
import com.crateo.auth.core.model.invite.InviteRow;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.core.persistence.IdCursors;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;

/**
 * Unit tests for {@code InviteQueryServiceImpl} with its repos mocked: the page query's bounds, order, limit and
 * status, the roles read only for a non-empty page, sorted by location and grouped per invite, and the next cursor.
 */
class InviteQueryServiceImplTest {

    private static final int PAGE_SIZE = 2;

    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final InvitationRoleRepo invitationRoleRepo = mock(InvitationRoleRepo.class);
    private final InviteQueryServiceImpl inviteQueryServiceImpl =
            new InviteQueryServiceImpl(invitationRepo, invitationRoleRepo);

    private final UUID businessId = Ids.newId();

    /**
     * Verifies a first page reads every ID newest first with one extra row and the status name, trims the extra row
     * into a next cursor, and gives each invite its roles sorted by location, or none.
     */
    @Test
    void firstPageGetsSortedRolesAndNextCursor() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        List<InviteRow> fetched = List.of(row(), row(), row());
        InviteRow first = fetched.get(0);
        InviteRow second = fetched.get(1);
        UUID ikejaId = Ids.newId();
        UUID lekkiId = Ids.newId();
        InviteRoleRow lekki = new InviteRoleRow(first.inviteId(), lekkiId, Role.SALES.name());
        InviteRoleRow ikeja = new InviteRoleRow(first.inviteId(), ikejaId, Role.MANAGER.name());
        when(invitationRepo.findPage(Sort.by(Sort.Direction.DESC, ID_ATTRIBUTE), Limit.of(PAGE_SIZE + 1), LOWEST_ID,
                HIGHEST_ID, InvitationStatus.PENDING.name(), businessId)).thenReturn(fetched);
        when(invitationRoleRepo.findByInvitations(businessId, List.of(first.inviteId(), second.inviteId())))
                .thenReturn(List.of(lekki, ikeja));

        CursorPage<ListedInvite> page =
                inviteQueryServiceImpl.list(new InviteListQuery(businessId, InvitationStatus.PENDING, pageRequest));

        assertThat(page.items()).containsExactly(new ListedInvite(first, List.of(ikeja, lekki)),
                new ListedInvite(second, List.of()));
        assertThat(page.nextCursor())
                .isEqualTo(IdCursors.page(fetched, pageRequest, InviteRow::inviteId).nextCursor());
    }

    /**
     * Verifies a cursor page in ascending order reads above the cursor's ID with no status filter, and a short page
     * has no next cursor.
     */
    @Test
    void ascendingCursorPageReadsAboveCursor() {
        InviteRow previous = row();
        CursorPageRequest firstAscending = new CursorPageRequest(null, 1, SortDirection.ASC);
        String cursor = IdCursors.page(List.of(previous, row()), firstAscending, InviteRow::inviteId).nextCursor();
        CursorPageRequest pageRequest = new CursorPageRequest(cursor, PAGE_SIZE, SortDirection.ASC);
        InviteRow next = row();
        when(invitationRepo.findPage(Sort.by(Sort.Direction.ASC, ID_ATTRIBUTE), Limit.of(PAGE_SIZE + 1),
                previous.inviteId(), HIGHEST_ID, null, businessId)).thenReturn(List.of(next));
        when(invitationRoleRepo.findByInvitations(businessId, List.of(next.inviteId()))).thenReturn(List.of());

        CursorPage<ListedInvite> page = inviteQueryServiceImpl.list(new InviteListQuery(businessId, null, pageRequest));

        assertThat(page.items()).containsExactly(new ListedInvite(next, List.of()));
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies an empty page is answered without reading any roles.
     */
    @Test
    void emptyPageSkipsRoles() {
        when(invitationRepo.findPage(Sort.by(Sort.Direction.DESC, ID_ATTRIBUTE), Limit.of(PAGE_SIZE + 1), LOWEST_ID,
                HIGHEST_ID, null, businessId)).thenReturn(List.of());

        CursorPage<ListedInvite> page = inviteQueryServiceImpl.list(
                new InviteListQuery(businessId, null, CursorPageRequest.first(PAGE_SIZE)));

        assertThat(page).isEqualTo(CursorPage.empty());
        verifyNoInteractions(invitationRoleRepo);
    }

    /**
     * Builds a pending invite row with a fresh, time-ordered invite ID.
     *
     * @return the row
     */
    private static InviteRow row() {
        return new InviteRow(Ids.newId(), EMAIL, InvitationStatus.PENDING.name(), Ids.newId(), FIRST_NAME,
                LAST_NAME, NOW);
    }
}
