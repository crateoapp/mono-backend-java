package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_ALREADY_MEMBER;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_BUSINESS_WIDE_ROLE_ALONE;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_DUPLICATE_LOCATION;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_LOCATION_REQUIRED;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_MEMBER_DEACTIVATED;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_NO_PENDING_INVITE;
import static com.crateo.auth.core.constant.InviteConstants.DETAIL_UNKNOWN_LOCATIONS;
import static com.crateo.auth.core.constant.RateLimitConstants.DETAIL_TOO_MANY_ATTEMPTS;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.dto.request.InviteRoleReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.InviteRevocation;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.InviteRecordService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;

/**
 * Unit tests for {@code InviteServiceImpl} with every collaborator mocked: each role rule, the invite limit, the
 * location check, the member check for active and deactivated members, the order of writing, sending and auditing
 * an accepted invite, and revoking a pending invite.
 */
class InviteServiceImplTest {

    private static final int ONE_ROW = 1;

    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final InventoryQueryApi inventoryQueryApi = mock(InventoryQueryApi.class);
    private final InviteRecordService inviteRecordService = mock(InviteRecordService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final VerificationEmailSender verificationEmailSender = mock(VerificationEmailSender.class);
    private final InviteServiceImpl inviteService = new InviteServiceImpl(CLOCK, customerApi, invitationRepo,
            membershipRepo, rateLimitService, inventoryQueryApi, inviteRecordService, securityAuditService,
            verificationEmailSender);

    private final UUID inviteId = Ids.newId();
    private final UUID invitedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final UUID apapaId = Ids.newId();

    /**
     * Verifies an accepted invite to two locations checks the limit and the locations, writes the invite, sends its
     * link with the business's name, audits {@code SUCCESS}, and returns the invite's ID.
     */
    @Test
    void invitesToLocations() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.MANAGER),
                new InviteRoleReq(apapaId, Role.SALES));
        stubActive(ikejaId, apapaId);
        stubAccepted(newInvite);
        InOrder inOrder = inOrder(rateLimitService, inventoryQueryApi, membershipRepo, inviteRecordService,
                verificationEmailSender, securityAuditService);

        assertThat(inviteService.invite(newInvite)).isEqualTo(inviteId);

        inOrder.verify(rateLimitService).requireInviteAllowed(businessId);
        inOrder.verify(inventoryQueryApi).findActiveLocations(
                new ActiveLocationsQuery(businessId, Set.of(ikejaId, apapaId)));
        inOrder.verify(membershipRepo).findStatusByEmail(EMAIL, businessId);
        inOrder.verify(inviteRecordService).create(newInvite);
        inOrder.verify(verificationEmailSender).sendInvite(inviteId, EMAIL, FIRST_NAME, BUSINESS_NAME);
        inOrder.verify(securityAuditService).audit(entry(AuditOutcome.SUCCESS));
    }

    /**
     * Verifies a business-wide role alone is accepted without asking InventoryModule about locations.
     *
     * @param role the business-wide role
     */
    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"OWNER", "ACCOUNTANT"})
    void invitesBusinessWideRoleWithoutLocationCheck(Role role) {
        NewInvite newInvite = newInvite(new InviteRoleReq(null, role));
        stubAccepted(newInvite);

        assertThat(inviteService.invite(newInvite)).isEqualTo(inviteId);

        verifyNoInteractions(inventoryQueryApi);
        verify(securityAuditService).audit(entry(AuditOutcome.SUCCESS));
    }

    /**
     * Verifies a business-wide role with a location is refused before the invite limit is touched.
     */
    @Test
    void refusesBusinessWideRoleWithLocation() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.OWNER));

        assertValidationFailure(() -> inviteService.invite(newInvite),
                String.format(DETAIL_BUSINESS_WIDE_ROLE_ALONE, Role.OWNER));
        verifyNoInteractions(rateLimitService, inventoryQueryApi, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies a business-wide role alongside another entry is refused.
     */
    @Test
    void refusesBusinessWideRoleWithOtherEntries() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.SALES),
                new InviteRoleReq(null, Role.ACCOUNTANT));

        assertValidationFailure(() -> inviteService.invite(newInvite),
                String.format(DETAIL_BUSINESS_WIDE_ROLE_ALONE, Role.ACCOUNTANT));
        verifyNoInteractions(rateLimitService);
    }

    /**
     * Verifies a location-scoped role without a location is refused.
     */
    @Test
    void refusesLocationRoleWithoutLocation() {
        NewInvite newInvite = newInvite(new InviteRoleReq(null, Role.MANAGER));

        assertValidationFailure(() -> inviteService.invite(newInvite),
                String.format(DETAIL_LOCATION_REQUIRED, Role.MANAGER));
        verifyNoInteractions(rateLimitService);
    }

    /**
     * Verifies two entries at the same location are refused.
     */
    @Test
    void refusesDuplicateLocation() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.MANAGER),
                new InviteRoleReq(ikejaId, Role.SALES));

        assertValidationFailure(() -> inviteService.invite(newInvite), DETAIL_DUPLICATE_LOCATION);
        verifyNoInteractions(rateLimitService);
    }

    /**
     * Verifies an invite over the business's limit is refused before any location or member lookup.
     */
    @Test
    void refusesOverInviteLimit() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.SALES));
        doThrow(new CrateoException(CommonErrorCode.RATE_LIMITED, DETAIL_TOO_MANY_ATTEMPTS))
                .when(rateLimitService).requireInviteAllowed(businessId);

        assertCrateoFailure(() -> inviteService.invite(newInvite), CommonErrorCode.RATE_LIMITED,
                DETAIL_TOO_MANY_ATTEMPTS);
        verifyNoInteractions(inventoryQueryApi, membershipRepo, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies an invite naming a location InventoryModule didn't confirm is refused, writing nothing.
     */
    @Test
    void refusesUnconfirmedLocation() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.MANAGER),
                new InviteRoleReq(apapaId, Role.SALES));
        stubActive(ikejaId);

        assertValidationFailure(() -> inviteService.invite(newInvite), DETAIL_UNKNOWN_LOCATIONS);
        verifyNoInteractions(membershipRepo, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies an answer of the right size naming a different location is refused: the size alone doesn't pass it.
     */
    @Test
    void refusesAnswerWithSwappedLocation() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.MANAGER),
                new InviteRoleReq(apapaId, Role.SALES));
        stubActive(ikejaId, Ids.newId());

        assertValidationFailure(() -> inviteService.invite(newInvite), DETAIL_UNKNOWN_LOCATIONS);
        verifyNoInteractions(membershipRepo, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies an answer holding an ID that wasn't asked for is refused, even though it contains every requested one.
     */
    @Test
    void refusesAnswerWithExtraLocation() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.MANAGER));
        stubActive(ikejaId, apapaId);

        assertValidationFailure(() -> inviteService.invite(newInvite), DETAIL_UNKNOWN_LOCATIONS);
        verifyNoInteractions(membershipRepo, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies an invite to an active member is refused with {@code AUTH_ALREADY_MEMBER} and audited, writing
     * nothing.
     */
    @Test
    void refusesActiveMember() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.SALES));
        stubActive(ikejaId);
        when(membershipRepo.findStatusByEmail(EMAIL, businessId))
                .thenReturn(Optional.of(MembershipStatus.ACTIVE.name()));

        assertCrateoFailure(() -> inviteService.invite(newInvite), AuthErrorCode.ALREADY_MEMBER,
                DETAIL_ALREADY_MEMBER);
        verify(securityAuditService).audit(entry(AuditOutcome.ALREADY_MEMBER));
        verifyNoInteractions(customerApi, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies an invite to a deactivated member is refused with {@code AUTH_MEMBER_DEACTIVATED} and audited,
     * writing nothing.
     */
    @Test
    void refusesDeactivatedMember() {
        NewInvite newInvite = newInvite(new InviteRoleReq(ikejaId, Role.SALES));
        stubActive(ikejaId);
        when(membershipRepo.findStatusByEmail(EMAIL, businessId))
                .thenReturn(Optional.of(MembershipStatus.DEACTIVATED.name()));

        assertCrateoFailure(() -> inviteService.invite(newInvite), AuthErrorCode.MEMBER_DEACTIVATED,
                DETAIL_MEMBER_DEACTIVATED);
        verify(securityAuditService).audit(entry(AuditOutcome.MEMBER_DEACTIVATED));
        verifyNoInteractions(customerApi, inviteRecordService, verificationEmailSender);
    }

    /**
     * Verifies {@code revoke} changes the business's pending invite to {@code REVOKED} now and audits
     * {@code SUCCESS} for the revoking user.
     */
    @Test
    void revokesPendingInvite() {
        InviteRevocation revocation = new InviteRevocation(inviteId, invitedBy, businessId, CLIENT_IP);
        when(invitationRepo.changeStatus(InvitationStatus.REVOKED.name(), NOW, InvitationStatus.PENDING.name(),
                inviteId, businessId)).thenReturn(ONE_ROW);

        inviteService.revoke(revocation);

        verify(securityAuditService).audit(revokeEntry(AuditOutcome.SUCCESS));
    }

    /**
     * Verifies {@code revoke} of an invite that is unknown, another business's or no longer pending is refused with
     * {@code COMMON_NOT_FOUND} and audited {@code INVITE_NOT_PENDING}.
     */
    @Test
    void refusesRevokeWithoutPendingInvite() {
        InviteRevocation revocation = new InviteRevocation(inviteId, invitedBy, businessId, CLIENT_IP);
        when(invitationRepo.changeStatus(InvitationStatus.REVOKED.name(), NOW, InvitationStatus.PENDING.name(),
                inviteId, businessId)).thenReturn(NO_ROWS_CHANGED);

        assertCrateoFailure(() -> inviteService.revoke(revocation), CommonErrorCode.NOT_FOUND,
                DETAIL_NO_PENDING_INVITE);
        verify(securityAuditService).audit(revokeEntry(AuditOutcome.INVITE_NOT_PENDING));
    }

    /**
     * Returns the {@code REVOKE_INVITE} audit entry with {@code outcome} for the test's user and business.
     *
     * @param outcome how the revoke ended
     * @return the entry
     */
    private AuditEntry revokeEntry(AuditOutcome outcome) {
        return new AuditEntry(AuditAction.REVOKE_INVITE, outcome, invitedBy, businessId, CLIENT_IP);
    }

    /**
     * Builds an invite of {@code EMAIL} to the test's business giving {@code roles}.
     *
     * @param roles the roles
     * @return the invite
     */
    private NewInvite newInvite(InviteRoleReq... roles) {
        return new NewInvite(EMAIL, List.of(roles), CLIENT_IP, invitedBy, FIRST_NAME, businessId);
    }

    /**
     * Makes InventoryModule answer that {@code locationIds} are the business's active locations.
     *
     * @param locationIds the locations it confirms
     */
    private void stubActive(UUID... locationIds) {
        when(inventoryQueryApi.findActiveLocations(any(ActiveLocationsQuery.class)))
                .thenReturn(new FindActiveLocationsResult(Set.of(locationIds)));
    }

    /**
     * Stubs the steps after the checks: no membership, the business's name, and the written invite's ID.
     *
     * @param newInvite the invite
     */
    private void stubAccepted(NewInvite newInvite) {
        when(membershipRepo.findStatusByEmail(EMAIL, businessId)).thenReturn(Optional.empty());
        when(customerApi.getBusiness(new BusinessQuery(businessId)))
                .thenReturn(new BusinessResult(businessId, BUSINESS_NAME));
        when(inviteRecordService.create(newInvite)).thenReturn(inviteId);
    }

    /**
     * Returns the {@code INVITE_USER} audit entry with {@code outcome} for the test's inviter.
     *
     * @param outcome how the invite ended
     * @return the entry
     */
    private AuditEntry entry(AuditOutcome outcome) {
        return new AuditEntry(AuditAction.INVITE_USER, outcome, invitedBy, businessId, CLIENT_IP);
    }
}
