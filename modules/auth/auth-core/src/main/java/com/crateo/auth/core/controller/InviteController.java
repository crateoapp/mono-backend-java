package com.crateo.auth.core.controller;

import com.crateo.auth.core.dto.request.invite.InvitePageReq;
import com.crateo.auth.core.dto.request.invite.InviteReq;
import com.crateo.auth.core.dto.response.invite.InviteRes;
import com.crateo.auth.core.dto.response.invite.InviteSummaryRes;
import com.crateo.auth.core.model.invite.InviteListQuery;
import com.crateo.auth.core.model.invite.InviteRevocation;
import com.crateo.auth.core.model.invite.ListedInvite;
import com.crateo.auth.core.model.invite.NewInvite;
import com.crateo.auth.core.service.invite.InviteQueryService;
import com.crateo.auth.core.service.invite.InviteService;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Invites to the signed-in user's business, listing them and their withdrawal, for users allowed
 * {@code BUSINESS_MANAGE}. The request runs in the business's {@code TenantContext} scope, set from the access token.
 */
@RestController
@RequestMapping("/api/v1/invites")
public class InviteController {

    private final InviteService inviteService;
    private final InviteQueryService inviteQueryService;

    /**
     * Creates the controller.
     *
     * @param inviteService      checks and writes invites, and sends their links
     * @param inviteQueryService lists invites
     */
    public InviteController(InviteService inviteService, InviteQueryService inviteQueryService) {
        this.inviteService = inviteService;
        this.inviteQueryService = inviteQueryService;
    }

    /**
     * Lists the business's invites a page at a time, newest first unless {@code query.getSortDir()} says otherwise,
     * each with its roles.
     *
     * @param principal the signed-in user and their business
     * @param query     the cursor, page size, direction and optional status
     * @return {@code 200} with the page
     */
    @GetMapping
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiPage<InviteSummaryRes>> list(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @ModelAttribute InvitePageReq query
    ) {
        CursorPage<ListedInvite> page = inviteQueryService.list(new InviteListQuery(principal.tenant().value(),
                query.getStatus(), query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, InviteSummaryRes::from));
    }

    /**
     * Invites {@code body.email()} to the business with {@code body.roles()}, replacing any pending invite to the same
     * email. The link is emailed in the background and expires after 7 days.
     *
     * @param request   the request, for the client IP
     * @param principal the signed-in user and their business
     * @param body      the email and roles
     * @return {@code 202} with the new invite's ID as {@code data}
     */
    @PostMapping
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<ApiResult<InviteRes>> invite(
            HttpServletRequest request,
            @AuthenticationPrincipal CrateoPrincipal principal,
            @Valid @RequestBody InviteReq body
    ) {
        UUID inviteId = inviteService.invite(new NewInvite(body.email(), body.roles(), request.getRemoteAddr(),
                principal.userId(), principal.firstName(), principal.tenant().value()));
        return ResponseEntity.accepted().body(ApiResult.of(new InviteRes(inviteId)));
    }

    /**
     * Withdraws the business's pending invite {@code inviteId}.
     *
     * @param request   the request, for the client IP
     * @param principal the signed-in user and their business
     * @param inviteId  the invite
     * @return {@code 204} with no body
     */
    @DeleteMapping("/{inviteId}")
    @PreAuthorize("@authz.can('BUSINESS_MANAGE')")
    public ResponseEntity<Void> revoke(
            HttpServletRequest request,
            @AuthenticationPrincipal CrateoPrincipal principal,
            @PathVariable UUID inviteId
    ) {
        inviteService.revoke(new InviteRevocation(inviteId, principal.userId(), principal.tenant().value(),
                request.getRemoteAddr()));
        return ResponseEntity.noContent().build();
    }
}
