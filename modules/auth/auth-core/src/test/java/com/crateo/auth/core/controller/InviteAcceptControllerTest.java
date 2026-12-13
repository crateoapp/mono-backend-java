package com.crateo.auth.core.controller;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.invite.AcceptInviteReq;
import com.crateo.auth.core.dto.request.invite.InspectInviteReq;
import com.crateo.auth.core.dto.response.invite.AcceptInviteRes;
import com.crateo.auth.core.dto.response.invite.InviteInspectionRes;
import com.crateo.auth.core.model.invite.InviteInspection;
import com.crateo.auth.core.service.invite.InviteAcceptService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.response.ApiResult;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Unit tests for {@code InviteAcceptController} called directly, with its service mocked: inspect answers the
 * invite's details or {@code valid=false}, and accept answers the joined business, each with the caller's address.
 */
class InviteAcceptControllerTest {

    private static final String TOKEN = "invite-token";

    private final InviteAcceptService inviteAcceptService = mock(InviteAcceptService.class);
    private final InviteAcceptController inviteAcceptController = new InviteAcceptController(inviteAcceptService);

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    /**
     * Sets the caller's address.
     */
    InviteAcceptControllerTest() {
        request.setRemoteAddr(CLIENT_IP);
    }

    /**
     * Verifies a valid link is answered {@code 200} with the invite's details.
     */
    @Test
    void inspectsValidLink() {
        InviteInspection inspection = new InviteInspection(NOW, BUSINESS_NAME, EMAIL, true);
        when(inviteAcceptService.inspect(TOKEN, CLIENT_IP)).thenReturn(Optional.of(inspection));

        ResponseEntity<ApiResult<InviteInspectionRes>> response =
                inviteAcceptController.inspect(request, new InspectInviteReq(TOKEN));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(InviteInspectionRes.valid(inspection)));
    }

    /**
     * Verifies a link the service can't read is answered {@code 200} with {@code valid=false}.
     */
    @Test
    void inspectsInvalidLink() {
        when(inviteAcceptService.inspect(TOKEN, CLIENT_IP)).thenReturn(Optional.empty());

        ResponseEntity<ApiResult<InviteInspectionRes>> response =
                inviteAcceptController.inspect(request, new InspectInviteReq(TOKEN));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(InviteInspectionRes.invalid()));
    }

    /**
     * Verifies an accept is handed on as sent and answered {@code 200} with the joined business.
     */
    @Test
    void acceptsInvite() {
        AcceptInviteReq body = new AcceptInviteReq(TOKEN, FIRST_NAME, LAST_NAME, null, NEW_PASSWORD);
        UUID businessId = Ids.newId();
        when(inviteAcceptService.accept(body, CLIENT_IP)).thenReturn(businessId);

        ResponseEntity<ApiResult<AcceptInviteRes>> response = inviteAcceptController.accept(request, body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(new AcceptInviteRes(businessId)));
    }
}
