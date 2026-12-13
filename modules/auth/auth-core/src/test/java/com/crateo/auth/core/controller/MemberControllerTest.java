package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.member.MemberPageReq;
import com.crateo.auth.core.dto.request.member.MemberRolesReq;
import com.crateo.auth.core.dto.request.member.MemberStatusReq;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.dto.response.member.MemberRes;
import com.crateo.auth.core.dto.response.role.RoleRes;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.HeldRole;
import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberListQuery;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.auth.core.model.member.MemberRow;
import com.crateo.auth.core.service.member.MemberQueryService;
import com.crateo.auth.core.service.member.MemberService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code MemberController} called directly, with its services mocked: status and role changes go on
 * with the caller's address, the signed-in user and their business, the list reads that business's members; every
 * endpoint asks for {@code BUSINESS_MANAGE}.
 */
class MemberControllerTest {

    private static final String CHANGE_STATUS = "changeStatus";
    private static final String CHANGE_ROLES = "changeRoles";
    private static final String LIST = "list";
    private static final String BUSINESS_MANAGE_CHECK = "@authz.can('BUSINESS_MANAGE')";
    private static final String CURSOR = "AZ8xY2Q3ZS1hYmNkLWVm";
    private static final String NEXT_CURSOR = "AZ8xY2Q3ZS1hYmNkLWZn";
    private static final int PAGE_SIZE = 5;

    private final MemberService memberService = mock(MemberService.class);
    private final MemberQueryService memberQueryService = mock(MemberQueryService.class);
    private final MemberController memberController = new MemberController(memberService, memberQueryService);

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Sets the caller's address.
     */
    MemberControllerTest() {
        request.setRemoteAddr(CLIENT_IP);
    }

    /**
     * Verifies the change is handed on with the member, the new status, the signed-in user, the token's business and
     * the remote address, and answered {@code 204} with no body.
     */
    @Test
    void changesStatus() {
        UUID memberId = Ids.newId();

        ResponseEntity<Void> response = memberController.changeStatus(request, principal, memberId,
                new MemberStatusReq(MembershipStatus.DEACTIVATED));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getBody()).isNull();
        verify(memberService).changeStatus(
                new MemberChange(memberId, MembershipStatus.DEACTIVATED, userId, businessId, CLIENT_IP));
    }

    /**
     * Verifies the endpoint is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void changeStatusRequiresBusinessManage() throws NoSuchMethodException {
        assertThat(MemberController.class
                .getMethod(CHANGE_STATUS, HttpServletRequest.class, CrateoPrincipal.class, UUID.class,
                        MemberStatusReq.class)
                .getAnnotation(PreAuthorize.class).value())
                .isEqualTo(BUSINESS_MANAGE_CHECK)
                .contains(Permission.BUSINESS_MANAGE.name());
    }

    /**
     * Verifies new roles are handed on with the member, the signed-in user, the token's business and the remote
     * address, and answered {@code 204} with no body.
     */
    @Test
    void changesRoles() {
        UUID memberId = Ids.newId();
        List<RoleReq> roles = List.of(new RoleReq(Ids.newId(), Role.SALES));

        ResponseEntity<Void> response = memberController.changeRoles(request, principal, memberId,
                new MemberRolesReq(roles));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getBody()).isNull();
        verify(memberService).changeRoles(new MemberRolesChange(memberId, roles, userId, businessId, CLIENT_IP));
    }

    /**
     * Verifies the role endpoint is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void changeRolesRequiresBusinessManage() throws NoSuchMethodException {
        assertThat(MemberController.class
                .getMethod(CHANGE_ROLES, HttpServletRequest.class, CrateoPrincipal.class, UUID.class,
                        MemberRolesReq.class)
                .getAnnotation(PreAuthorize.class).value())
                .isEqualTo(BUSINESS_MANAGE_CHECK);
    }

    /**
     * Verifies the list asks for the token's business with the query's status and page, and answers {@code 200} with
     * the page mapped to {@code MemberRes}, an all-locations role shown with no location.
     */
    @Test
    void listsMembers() {
        MemberPageReq query = new MemberPageReq();
        query.setStatus(MembershipStatus.ACTIVE);
        query.setCursor(CURSOR);
        query.setSize(PAGE_SIZE);
        query.setSortDir(SortDirection.ASC);
        UUID membershipId = Ids.newId();
        UUID locationId = Ids.newId();
        MemberRow row = new MemberRow(membershipId, userId, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL,
                MembershipStatus.ACTIVE.name(), NOW);
        ListedMember listed = new ListedMember(row, List.of(new HeldRole(membershipId, ALL_LOCATIONS_ID,
                Role.OWNER.name()), new HeldRole(membershipId, locationId, Role.SALES.name())));
        when(memberQueryService.list(new MemberListQuery(businessId, MembershipStatus.ACTIVE,
                new CursorPageRequest(CURSOR, PAGE_SIZE, SortDirection.ASC))))
                .thenReturn(CursorPage.of(List.of(listed), NEXT_CURSOR));

        ResponseEntity<ApiPage<MemberRes>> response = memberController.list(principal, query);

        MemberRes expected = new MemberRes(userId, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL,
                MembershipStatus.ACTIVE, NOW, List.of(new RoleRes(null, Role.OWNER),
                new RoleRes(locationId, Role.SALES)));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(CursorPage.of(List.of(expected), NEXT_CURSOR)));
    }

    /**
     * Verifies the list endpoint is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void listRequiresBusinessManage() throws NoSuchMethodException {
        assertThat(MemberController.class.getMethod(LIST, CrateoPrincipal.class, MemberPageReq.class)
                .getAnnotation(PreAuthorize.class).value())
                .isEqualTo(BUSINESS_MANAGE_CHECK);
    }
}
