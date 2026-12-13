package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.invite.AcceptInviteReq;
import com.crateo.auth.core.dto.request.invite.InspectInviteReq;
import com.crateo.auth.core.dto.response.invite.AcceptInviteRes;
import com.crateo.auth.core.dto.response.invite.InviteInspectionRes;
import com.crateo.auth.core.service.invite.InviteAcceptService;
import com.crateo.platform.contracts.response.ApiResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inspecting and accepting invites from their link, open without an access token.
 */
@RestController
@RequestMapping("/api/v1/public/invites")
public class InviteAcceptController {

    private final InviteAcceptService inviteAcceptService;

    /**
     * Creates the controller.
     *
     * @param inviteAcceptService inspects and accepts invites
     */
    public InviteAcceptController(InviteAcceptService inviteAcceptService) {
        this.inviteAcceptService = inviteAcceptService;
    }

    /**
     * Reads the link's invite without using the link.
     *
     * @param request the request, for the client IP
     * @param body    the token from the link
     * @return {@code 200} with the invite's details, or {@code valid=false}, as {@code data}
     */
    @PostMapping("/inspect")
    public ResponseEntity<ApiResult<InviteInspectionRes>> inspect(
            HttpServletRequest request,
            @Valid @RequestBody InspectInviteReq body
    ) {
        InviteInspectionRes inspection = inviteAcceptService.inspect(body.token(), request.getRemoteAddr())
                .map(InviteInspectionRes::valid)
                .orElseGet(InviteInspectionRes::invalid);
        return ResponseEntity.ok(ApiResult.of(inspection));
    }

    /**
     * Accepts the link's invite; the user signs in afterwards.
     *
     * @param request the request, for the client IP
     * @param body    the token from the link and, for a new account, the names and password
     * @return {@code 200} with the joined business as {@code data}
     */
    @PostMapping("/accept")
    public ResponseEntity<ApiResult<AcceptInviteRes>> accept(
            HttpServletRequest request,
            @Valid @RequestBody AcceptInviteReq body
    ) {
        UUID businessId = inviteAcceptService.accept(body, request.getRemoteAddr());
        return ResponseEntity.ok(ApiResult.of(new AcceptInviteRes(businessId)));
    }
}
