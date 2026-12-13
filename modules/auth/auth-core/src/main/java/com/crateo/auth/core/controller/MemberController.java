package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.member.MemberPageReq;
import com.crateo.auth.core.dto.request.member.MemberRolesReq;
import com.crateo.auth.core.dto.request.member.MemberStatusReq;
import com.crateo.auth.core.dto.response.member.MemberRes;
import com.crateo.auth.core.model.member.ListedMember;
import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberListQuery;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.auth.core.service.member.MemberQueryService;
import com.crateo.auth.core.service.member.MemberService;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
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
    private final MemberQueryService memberQueryService;

    /**
     * Creates the controller.
     *
     * @param memberService      changes members' status and roles
     * @param memberQueryService lists members
     */
    public MemberController(MemberService memberService, MemberQueryService memberQueryService) {
        this.memberService = memberService;
        this.memberQueryService = memberQueryService;
    }

    /**
     * Lists the business's members a page at a time, newest first unless {@code query.getSortDir()} says otherwise,
     * each with their roles.
     *
     * @param principal the signed-in user and their business
     * @param query     the cursor, page size, direction and optional status
     * @return {@code 200} with the page
     */
    @GetMapping
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiPage<MemberRes>> list(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @ModelAttribute MemberPageReq query
    ) {
        CursorPage<ListedMember> page = memberQueryService.list(new MemberListQuery(principal.tenant().value(),
                query.getStatus(), query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, MemberRes::from));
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
