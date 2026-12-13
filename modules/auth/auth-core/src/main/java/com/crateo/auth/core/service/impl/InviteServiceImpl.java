package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.InviteConstants.BUSINESS_WIDE_ROLES;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_BUSINESS_WIDE_ROLE_ALONE;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_DUPLICATE_LOCATION;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_LOCATION_REQUIRED;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_NO_PENDING_INVITE;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_UNKNOWN_LOCATIONS;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.dto.request.InviteRoleReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MemberRefusal;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.InviteRevocation;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.InviteRecordService;
import com.crateo.auth.core.service.InviteService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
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
    private final RateLimitService rateLimitService;
    private final InventoryQueryApi inventoryQueryApi;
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
     * @param rateLimitService        the per-business invite limit
     * @param inventoryQueryApi       checks the locations belong to the business and are active
     * @param inviteRecordService     writes the invite
     * @param securityAuditService    the security audit log
     * @param verificationEmailSender sends the link in the background
     */
    public InviteServiceImpl(
            Clock clock,
            CustomerApi customerApi,
            InvitationRepo invitationRepo,
            MembershipRepo membershipRepo,
            RateLimitService rateLimitService,
            InventoryQueryApi inventoryQueryApi,
            InviteRecordService inviteRecordService,
            SecurityAuditService securityAuditService,
            VerificationEmailSender verificationEmailSender
    ) {
        this.clock = clock;
        this.customerApi = customerApi;
        this.invitationRepo = invitationRepo;
        this.membershipRepo = membershipRepo;
        this.rateLimitService = rateLimitService;
        this.inventoryQueryApi = inventoryQueryApi;
        this.inviteRecordService = inviteRecordService;
        this.securityAuditService = securityAuditService;
        this.verificationEmailSender = verificationEmailSender;
    }

    @Override
    public UUID invite(NewInvite newInvite) {
        requireValidRoles(newInvite.roles());
        rateLimitService.requireInviteAllowed(newInvite.businessId());
        requireActiveLocations(newInvite.roles(), newInvite.businessId());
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
     * Checks {@code roles} in one pass: {@code OWNER} or {@code ACCOUNTANT} must be the only entry, with no location;
     * every other role needs a location, and no location may appear twice. O(n) in the entries.
     *
     * @param roles the roles the invite gives
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} naming the first broken rule
     */
    private static void requireValidRoles(List<InviteRoleReq> roles) {
        Set<UUID> seen = new HashSet<>();
        for (InviteRoleReq role : roles) {
            if (BUSINESS_WIDE_ROLES.contains(role.role())) {
                if (roles.size() > 1 || Objects.nonNull(role.locationId())) {
                    throw invalid(String.format(DETAIL_BUSINESS_WIDE_ROLE_ALONE, role.role()));
                }
            } else if (Objects.isNull(role.locationId())) {
                throw invalid(String.format(DETAIL_LOCATION_REQUIRED, role.role()));
            } else if (!seen.add(role.locationId())) {
                throw invalid(DETAIL_DUPLICATE_LOCATION);
            }
        }
    }

    /**
     * Asks InventoryModule which of the roles' locations are active locations of {@code businessId}, and refuses the
     * invite unless the answer is exactly those locations. Asks nothing for a business-wide role, which has no
     * location. The refusal never says which location failed or why, so another business's location IDs can't be
     * probed.
     *
     * @param roles      the checked roles
     * @param businessId the business
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a location is unknown, inactive or another
     *                         business's
     */
    private void requireActiveLocations(List<InviteRoleReq> roles, UUID businessId) {
        Set<UUID> locationIds = roles.stream()
                .map(InviteRoleReq::locationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (CollectionUtils.isEmpty(locationIds)) {
            return;
        }
        Set<UUID> active = inventoryQueryApi.findActiveLocations(new ActiveLocationsQuery(businessId, locationIds))
                .locationIds();
        if (active.size() != locationIds.size() || !active.containsAll(locationIds)) {
            throw invalid(DETAIL_UNKNOWN_LOCATIONS);
        }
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
     * Builds the {@code COMMON_VALIDATION_FAILED} error for {@code detail}.
     *
     * @param detail the client-visible message
     * @return the exception to throw
     */
    private static CrateoException invalid(String detail) {
        return new CrateoException(CommonErrorCode.VALIDATION_FAILED, detail);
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
