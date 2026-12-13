package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.MemberRolesReq;
import com.crateo.auth.core.dto.request.MemberStatusReq;
import com.crateo.auth.core.model.MemberChange;
import com.crateo.auth.core.model.MemberRolesChange;
import com.crateo.auth.core.service.MemberService;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Members of the signed-in user's business, for users allowed {@code BUSINESS_MANAGE}. The request runs in the
 * business's {@code TenantContext} scope, set from the access token.
 */
@RestController
@RequestMapping("/api/v1/members")
public class MemberController {

    private final MemberService memberService;

    /**
     * Creates the controller.
     *
     * @param memberService changes members' status and roles
     */
    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    /**
     * Sets the status of the business's member {@code userId}; deactivation ends their access at once.
     *
     * @param request   the request, for the client IP
     * @param principal the signed-in user and their business
     * @param userId    the member
     * @param body      the new status
     * @return {@code 204} with no body
     */
    @PatchMapping("/{userId}/status")
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<Void> changeStatus(
            HttpServletRequest request,
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID userId,
            @Valid @RequestBody MemberStatusReq body
    ) {
        memberService.changeStatus(new MemberChange(userId, body.status(), principal.userId(),
                principal.tenant().value(), request.getRemoteAddr()));
        return ResponseEntity.noContent().build();
    }

    /**
     * Replaces the roles of the business's member {@code userId}; their next request or refresh carries the new ones.
     *
     * @param request   the request, for the client IP
     * @param principal the signed-in user and their business
     * @param userId    the member
     * @param body      the new roles
     * @return {@code 204} with no body
     */
    @PutMapping("/{userId}/roles")
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<Void> changeRoles(
            HttpServletRequest request,
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID userId,
            @Valid @RequestBody MemberRolesReq body
    ) {
        memberService.changeRoles(new MemberRolesChange(userId, body.roles(), principal.userId(),
                principal.tenant().value(), request.getRemoteAddr()));
        return ResponseEntity.noContent().build();
    }
}
