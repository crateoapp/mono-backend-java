package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.InviteReq;
import com.crateo.auth.core.dto.request.InviteRoleReq;
import com.crateo.auth.core.dto.response.InviteRes;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.service.InviteService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.response.ApiResult;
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
 * Unit tests for {@code InviteController} called directly, with its service mocked: the invite goes on with the
 * caller's address, the signed-in user and their business, and is answered {@code 202} with the invite's ID; the
 * endpoint asks for {@code BUSINESS_MANAGE}.
 */
class InviteControllerTest {

    private static final String INVITE = "invite";
    private static final String BUSINESS_MANAGE_CHECK = "@authz.can('BUSINESS_MANAGE')";

    private final InviteService inviteService = mock(InviteService.class);
    private final InviteController inviteController = new InviteController(inviteService);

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
        List<InviteRoleReq> roles = List.of(new InviteRoleReq(Ids.newId(), Role.SALES));
        UUID inviteId = Ids.newId();
        when(inviteService.invite(new NewInvite(EMAIL, roles, CLIENT_IP, userId, FIRST_NAME, businessId)))
                .thenReturn(inviteId);

        ResponseEntity<ApiResult<InviteRes>> response =
                inviteController.invite(request, principal, new InviteReq(EMAIL, roles));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(new InviteRes(inviteId)));
    }

    /**
     * Verifies the endpoint is guarded by the {@code authz} bean's {@code BUSINESS_MANAGE} check, a permission in the
     * shared vocabulary.
     *
     * @throws NoSuchMethodException if the method is renamed
     */
    @Test
    void requiresBusinessManage() throws NoSuchMethodException {
        PreAuthorize preAuthorize = InviteController.class
                .getMethod(INVITE, HttpServletRequest.class, CrateoPrincipal.class, InviteReq.class)
                .getAnnotation(PreAuthorize.class);

        assertThat(preAuthorize.value())
                .isEqualTo(BUSINESS_MANAGE_CHECK)
                .contains(Permission.BUSINESS_MANAGE.name());
    }
}
