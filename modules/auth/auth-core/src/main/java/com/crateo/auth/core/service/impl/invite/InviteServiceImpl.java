package com.crateo.auth.core.service.impl.invite;

import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_NO_PENDING_INVITE;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.core.component.RoleSetValidator;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MemberRefusal;
import com.crateo.auth.core.model.invite.InviteRevocation;
import com.crateo.auth.core.model.invite.NewInvite;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.invite.InviteRecordService;
import com.crateo.auth.core.service.invite.InviteService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code InviteService} implementation; its behaviour, constraints and method documentation live on the
 * interface. Holds no transaction itself.
 */
@Service
public class InviteServiceImpl implements InviteService {

    private static final Logger log = LoggerFactory.getLogger(InviteServiceImpl.class);

    private final Clock clock;
    private final CustomerApi customerApi;
    private final InvitationRepo invitationRepo;
    private final MembershipRepo membershipRepo;
    private final RoleSetValidator roleSetValidator;
    private final RateLimitService rateLimitService;
    private final InviteRecordService inviteRecordService;
    private final SecurityAuditService securityAuditService;
    private final VerificationEmailSender verificationEmailSender;

    /**
     * Creates the service.
     *
     * @param clock                   the clock that dates a revoke
     * @param customerApi             reads the business's name, for the email
     * @param invitationRepo          revokes invites
     * @param membershipRepo          finds the email's membership status in the business
     * @param roleSetValidator        checks the roles and their locations
     * @param rateLimitService        the per-business invite limit
     * @param inviteRecordService     writes the invite
     * @param securityAuditService    the security audit log
     * @param verificationEmailSender sends the link in the background
     */
    public InviteServiceImpl(
            Clock clock,
            CustomerApi customerApi,
            InvitationRepo invitationRepo,
            MembershipRepo membershipRepo,
            RoleSetValidator roleSetValidator,
            RateLimitService rateLimitService,
            InviteRecordService inviteRecordService,
            SecurityAuditService securityAuditService,
            VerificationEmailSender verificationEmailSender
    ) {
        this.clock = clock;
        this.customerApi = customerApi;
        this.invitationRepo = invitationRepo;
        this.membershipRepo = membershipRepo;
        this.roleSetValidator = roleSetValidator;
        this.rateLimitService = rateLimitService;
        this.inviteRecordService = inviteRecordService;
        this.securityAuditService = securityAuditService;
        this.verificationEmailSender = verificationEmailSender;
    }

    @Override
    public UUID invite(NewInvite newInvite) {
        roleSetValidator.requireValidShape(newInvite.roles());
        rateLimitService.requireInviteAllowed(newInvite.businessId());
        roleSetValidator.requireActiveLocations(newInvite.roles(), newInvite.businessId());
        requireNotMember(newInvite);
        String businessName = customerApi.getBusiness(new BusinessQuery(newInvite.businessId())).name();
        UUID inviteId = inviteRecordService.create(newInvite);
        verificationEmailSender.sendInvite(inviteId, newInvite.email(), newInvite.inviterName(), businessName);
        audit(AuditOutcome.SUCCESS, newInvite);
        log.info("User {} invited someone to business {} ({}) as invite {}", newInvite.invitedBy(),
                newInvite.businessId(), businessName, inviteId);
        return inviteId;
    }

    @Override
    public void revoke(InviteRevocation revocation) {
        int changed = invitationRepo.changeStatus(InvitationStatus.REVOKED.name(), clock.instant(),
                InvitationStatus.PENDING.name(), revocation.inviteId(), revocation.businessId());
        if (changed == NO_ROWS_CHANGED) {
            audit(AuditOutcome.INVITE_NOT_PENDING, revocation);
            throw new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL_NO_PENDING_INVITE);
        }
        audit(AuditOutcome.SUCCESS, revocation);
        log.info("User {} revoked invite {} to business {}", revocation.revokedBy(), revocation.inviteId(),
                revocation.businessId());
    }

    /**
     * Refuses, and audits, an invite to anyone with a membership in {@code newInvite}'s business, whatever its
     * status: a deactivated member is reactivated, not invited again.
     *
     * @param newInvite the invite being made
     * @throws CrateoException with {@code AUTH_MEMBER_DEACTIVATED} when the email is a deactivated member's, or
     *                         {@code AUTH_ALREADY_MEMBER} when it is an active member's
     */
    private void requireNotMember(NewInvite newInvite) {
        membershipRepo.findStatusByEmail(newInvite.email(), newInvite.businessId())
                .map(MemberRefusal::forStatus)
                .ifPresent(refusal -> {
                    audit(refusal.outcome(), newInvite);
                    throw refusal.exception();
                });
    }

    /**
     * Writes one {@code INVITE_USER} audit entry for {@code newInvite}'s inviter, business and client IP.
     *
     * @param outcome   how it ended
     * @param newInvite the invite being made
     */
    private void audit(AuditOutcome outcome, NewInvite newInvite) {
        securityAuditService.audit(new AuditEntry(AuditAction.INVITE_USER, outcome, newInvite.invitedBy(),
                newInvite.businessId(), newInvite.clientIp()));
    }

    /**
     * Writes one {@code REVOKE_INVITE} audit entry for {@code revocation}'s user, business and client IP.
     *
     * @param outcome    how it ended
     * @param revocation the revocation
     */
    private void audit(AuditOutcome outcome, InviteRevocation revocation) {
        securityAuditService.audit(new AuditEntry(AuditAction.REVOKE_INVITE, outcome, revocation.revokedBy(),
                revocation.businessId(), revocation.clientIp()));
    }
}
