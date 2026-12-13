package com.crateo.auth.core.service.impl.member;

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

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.HeldRole;
import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberListQuery;
import com.crateo.auth.core.model.member.MemberRow;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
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
 * Unit tests for {@code MemberQueryServiceImpl} with its repos mocked: the page query's bounds, order, limit and
 * status, the roles read only for a non-empty page, sorted by location and grouped per member, and the next cursor.
 */
class MemberQueryServiceImplTest {

    private static final int PAGE_SIZE = 2;

    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MembershipRoleRepo membershipRoleRepo = mock(MembershipRoleRepo.class);
    private final MemberQueryServiceImpl memberQueryServiceImpl =
            new MemberQueryServiceImpl(membershipRepo, membershipRoleRepo);

    private final UUID businessId = Ids.newId();

    /**
     * Verifies a first page reads every ID newest first with one extra row and the status name, trims the extra row
     * into a next cursor, and gives each member its roles sorted by location, or none.
     */
    @Test
    void firstPageGetsSortedRolesAndNextCursor() {
        CursorPageRequest pageRequest = CursorPageRequest.first(PAGE_SIZE);
        List<MemberRow> fetched = List.of(row(), row(), row());
        MemberRow first = fetched.get(0);
        MemberRow second = fetched.get(1);
        UUID ikejaId = Ids.newId();
        UUID lekkiId = Ids.newId();
        HeldRole lekki = new HeldRole(first.membershipId(), lekkiId, Role.SALES.name());
        HeldRole ikeja = new HeldRole(first.membershipId(), ikejaId, Role.MANAGER.name());
        when(membershipRepo.findPage(Sort.by(Sort.Direction.DESC, ID_ATTRIBUTE), Limit.of(PAGE_SIZE + 1), LOWEST_ID,
                HIGHEST_ID, MembershipStatus.ACTIVE.name(), businessId)).thenReturn(fetched);
        when(membershipRoleRepo.findByMemberships(businessId, List.of(first.membershipId(), second.membershipId())))
                .thenReturn(List.of(lekki, ikeja));

        CursorPage<ListedMember> page =
                memberQueryServiceImpl.list(new MemberListQuery(businessId, MembershipStatus.ACTIVE, pageRequest));

        assertThat(page.items()).containsExactly(new ListedMember(first, List.of(ikeja, lekki)),
                new ListedMember(second, List.of()));
        assertThat(page.nextCursor())
                .isEqualTo(IdCursors.page(fetched, pageRequest, MemberRow::membershipId).nextCursor());
    }

    /**
     * Verifies a cursor page in ascending order reads above the cursor's ID with no status filter, and a short page
     * has no next cursor.
     */
    @Test
    void ascendingCursorPageReadsAboveCursor() {
        MemberRow previous = row();
        CursorPageRequest firstAscending = new CursorPageRequest(null, 1, SortDirection.ASC);
        String cursor = IdCursors.page(List.of(previous, row()), firstAscending, MemberRow::membershipId).nextCursor();
        CursorPageRequest pageRequest = new CursorPageRequest(cursor, PAGE_SIZE, SortDirection.ASC);
        MemberRow next = row();
        when(membershipRepo.findPage(Sort.by(Sort.Direction.ASC, ID_ATTRIBUTE), Limit.of(PAGE_SIZE + 1),
                previous.membershipId(), HIGHEST_ID, null, businessId)).thenReturn(List.of(next));
        when(membershipRoleRepo.findByMemberships(businessId, List.of(next.membershipId()))).thenReturn(List.of());

        CursorPage<ListedMember> page = memberQueryServiceImpl.list(new MemberListQuery(businessId, null, pageRequest));

        assertThat(page.items()).containsExactly(new ListedMember(next, List.of()));
        assertThat(page.nextCursor()).isNull();
    }

    /**
     * Verifies an empty page is answered without reading any roles.
     */
    @Test
    void emptyPageSkipsRoles() {
        when(membershipRepo.findPage(Sort.by(Sort.Direction.DESC, ID_ATTRIBUTE), Limit.of(PAGE_SIZE + 1), LOWEST_ID,
                HIGHEST_ID, null, businessId)).thenReturn(List.of());

        CursorPage<ListedMember> page = memberQueryServiceImpl.list(
                new MemberListQuery(businessId, null, CursorPageRequest.first(PAGE_SIZE)));

        assertThat(page).isEqualTo(CursorPage.empty());
        verifyNoInteractions(membershipRoleRepo);
    }

    /**
     * Builds an active member row with a fresh, time-ordered membership ID.
     *
     * @return the row
     */
    private static MemberRow row() {
        return new MemberRow(Ids.newId(), Ids.newId(), FIRST_NAME, LAST_NAME, null, EMAIL,
                MembershipStatus.ACTIVE.name(), NOW);
    }
}
