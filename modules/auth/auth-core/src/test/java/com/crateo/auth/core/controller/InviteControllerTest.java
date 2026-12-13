package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.invite.InvitePageReq;
import com.crateo.auth.core.dto.request.invite.InviteReq;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.dto.response.invite.InviteRes;
import com.crateo.auth.core.dto.response.invite.InviteSummaryRes;
import com.crateo.auth.core.dto.response.invite.InviterRes;
import com.crateo.auth.core.dto.response.role.RoleRes;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.model.invite.InviteListQuery;
import com.crateo.auth.core.model.invite.InviteRevocation;
import com.crateo.auth.core.model.invite.InviteRoleRow;
import com.crateo.auth.core.model.invite.InviteRow;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.auth.core.model.invite.NewInvite;
import com.crateo.auth.core.service.invite.InviteQueryService;
import com.crateo.auth.core.service.invite.InviteService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code InviteController} called directly, with its services mocked: the invite and the revoke go on
 * with the caller's address, the signed-in user and their business, the list reads that business's invites; every
 * endpoint asks for {@code BUSINESS_MANAGE}.
 */
class InviteControllerTest {

    private static final String INVITE = "invite";
    private static final String REVOKE = "revoke";
    private static final String LIST = "list";
    private static final String BUSINESS_MANAGE_CHECK = "@authz.can('BUSINESS_MANAGE')";
    private static final String CURSOR = "AZ8xY2Q3ZS1hYmNkLWVm";
    private static final String NEXT_CURSOR = "AZ8xY2Q3ZS1hYmNkLWZn";
    private static final int PAGE_SIZE = 5;

    private final InviteService inviteService = mock(InviteService.class);
    private final InviteQueryService inviteQueryService = mock(InviteQueryService.class);
    private final InviteController inviteController = new InviteController(inviteService, inviteQueryService);

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);

    /**
     * Sets the caller's address.
     */
    InviteControllerTest() {
        request.setRemoteAddr(CLIENT_IP);
    }

    /**
     * Verifies the invite is handed on with the remote address, the user's ID and first name and the token's
     * business, and answered {@code 202} with the invite's ID.
     */
    @Test
    void acceptsInviteWithId() {
        List<RoleReq> roles = List.of(new RoleReq(Ids.newId(), Role.SALES));
        UUID inviteId = Ids.newId();
        when(inviteService.invite(new NewInvite(EMAIL, roles, CLIENT_IP, userId, FIRST_NAME, businessId)))
                .thenReturn(inviteId);

        ResponseEntity<ApiResult<InviteRes>> response =
                inviteController.invite(request, principal, new InviteReq(EMAIL, roles));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(new InviteRes(inviteId)));
    }

    /**
     * Verifies the revoke is handed on with the invite, the signed-in user, the token's business and the remote
     * address, and answered {@code 204} with no body.
     */
    @Test
    void revokesInvite() {
        UUID inviteId = Ids.newId();

        ResponseEntity<Void> response = inviteController.revoke(request, principal, inviteId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getBody()).isNull();
        verify(inviteService).revoke(new InviteRevocation(inviteId, userId, businessId, CLIENT_IP));
    }

    /**
     * Verifies the invite endpoint is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check, a permission
     * in the shared vocabulary.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void inviteRequiresBusinessManage() throws NoSuchMethodException {
        assertBusinessManage(InviteController.class
                .getMethod(INVITE, HttpServletRequest.class, CrateoPrincipal.class, InviteReq.class));
    }

    /**
     * Verifies the revoke endpoint is guarded by the same {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void revokeRequiresBusinessManage() throws NoSuchMethodException {
        assertBusinessManage(InviteController.class
                .getMethod(REVOKE, HttpServletRequest.class, CrateoPrincipal.class, UUID.class));
    }

    /**
     * Verifies the list asks for the token's business with the query's status and page, and answers {@code 200} with
     * the page mapped to {@code InviteSummaryRes}, an all-locations role shown with no location.
     */
    @Test
    void listsInvites() {
        InvitePageReq query = new InvitePageReq();
        query.setStatus(InvitationStatus.PENDING);
        query.setCursor(CURSOR);
        query.setSize(PAGE_SIZE);
        query.setSortDir(SortDirection.ASC);
        InviteRow row = new InviteRow(Ids.newId(), EMAIL, InvitationStatus.PENDING.name(), userId, FIRST_NAME,
                LAST_NAME, NOW);
        ListedInvite listed = new ListedInvite(row,
                List.of(new InviteRoleRow(row.inviteId(), ALL_LOCATIONS_ID, Role.ACCOUNTANT.name())));
        when(inviteQueryService.list(new InviteListQuery(businessId, InvitationStatus.PENDING,
                new CursorPageRequest(CURSOR, PAGE_SIZE, SortDirection.ASC))))
                .thenReturn(CursorPage.of(List.of(listed), NEXT_CURSOR));

        ResponseEntity<ApiPage<InviteSummaryRes>> response = inviteController.list(principal, query);

        InviteSummaryRes expected = new InviteSummaryRes(row.inviteId(), EMAIL, InvitationStatus.PENDING,
                new InviterRes(userId, FIRST_NAME, LAST_NAME), NOW, List.of(new RoleRes(null, Role.ACCOUNTANT)));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(CursorPage.of(List.of(expected), NEXT_CURSOR)));
    }

    /**
     * Verifies the list endpoint is guarded by the same {@code BUSINESS_MANAGE} check.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void listRequiresBusinessManage() throws NoSuchMethodException {
        assertBusinessManage(InviteController.class.getMethod(LIST, CrateoPrincipal.class, InvitePageReq.class));
    }

    /**
     * Asserts {@code endpoint}'s {@code PreAuthorize} is the {@code BUSINESS_MANAGE} check.
     *
     * @param endpoint the controller method
     */
    private static void assertBusinessManage(Method endpoint) {
        assertThat(endpoint.getAnnotation(PreAuthorize.class).value())
                .isEqualTo(BUSINESS_MANAGE_CHECK)
                .contains(Permission.BUSINESS_MANAGE.name());
    }
}
