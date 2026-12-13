package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.crateo.auth.core.dto.request.MemberRolesReq;
import com.crateo.auth.core.dto.request.MemberStatusReq;
import com.crateo.auth.core.dto.request.RoleReq;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MemberChange;
import com.crateo.auth.core.model.MemberRolesChange;
import com.crateo.auth.core.service.MemberService;
import com.crateo.platform.contracts.id.Ids;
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
 * Unit tests for {@code MemberController} called directly, with its service mocked: status and role changes go on
 * with the caller's address, the signed-in user and their business, and ask for {@code BUSINESS_MANAGE}.
 */
class MemberControllerTest {

    private static final String CHANGE_STATUS = "changeStatus";
    private static final String CHANGE_ROLES = "changeRoles";
    private static final String BUSINESS_MANAGE_CHECK = "@authz.can('BUSINESS_MANAGE')";

    private final MemberService memberService = mock(MemberService.class);
    private final MemberController memberController = new MemberController(memberService);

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
}
