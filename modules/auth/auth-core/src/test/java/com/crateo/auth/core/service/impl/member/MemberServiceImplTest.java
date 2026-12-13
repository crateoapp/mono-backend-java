package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_CANNOT_DEACTIVATE_SELF;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_LAST_OWNER;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_LAST_OWNER_DEMOTED;
import static com.crateo.auth.core.constant.member.MemberConstants.DETAIL_MEMBER_NOT_FOUND;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_LOCATION_REQUIRED;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_UNKNOWN_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.component.AuthVersionStore;
import com.crateo.auth.core.component.RoleSetValidator;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.MemberChange;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.service.member.MemberRecordService;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Unit tests for {@code MemberServiceImpl} with a real {@code RoleSetValidator} and every other collaborator mocked:
 * status and role changes, the steps after each, the no-op when nothing changes, and each refusal and its audit.
 */
class MemberServiceImplTest {

    private static final String OTHER_FAILURE = "Something else failed";

    private final AuthVersionStore authVersionStore = mock(AuthVersionStore.class);
    private final InventoryQueryApi inventoryQueryApi = mock(InventoryQueryApi.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final MemberRecordService memberRecordService = mock(MemberRecordService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final MemberServiceImpl memberService = new MemberServiceImpl(authVersionStore,
            new RoleSetValidator(inventoryQueryApi), membershipService, memberRecordService, securityAuditService);

    private final UUID userId = Ids.newId();
    private final UUID changedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final MemberChange deactivation = change(userId, MembershipStatus.DEACTIVATED);
    private final MemberChange reactivation = change(userId, MembershipStatus.ACTIVE);
    private final MemberRolesChange rolesChange = rolesChange(new RoleReq(ikejaId, Role.MANAGER));

    /**
     * Verifies a deactivation raises the member's authorization version, audits {@code SUCCESS}, then drops their
     * cached access.
     */
    @Test
    void deactivatesThenRevokesAccess() {
        when(memberRecordService.deactivate(deactivation)).thenReturn(OptionalLong.of(AUTH_VERSION));

        memberService.changeStatus(deactivation);

        InOrder order = inOrder(memberRecordService, authVersionStore, securityAuditService, membershipService);
        order.verify(memberRecordService).deactivate(deactivation);
        order.verify(authVersionStore).raise(userId, AUTH_VERSION);
        order.verify(securityAuditService).audit(entry(AuditAction.DEACTIVATE_MEMBER, AuditOutcome.SUCCESS));
        order.verify(membershipService).evictAccess(userId);
    }

    /**
     * Verifies deactivating a member already deactivated does nothing more: no version raise, eviction or audit.
     */
    @Test
    void deactivatingDeactivatedMemberIsNoOp() {
        when(memberRecordService.deactivate(deactivation)).thenReturn(OptionalLong.empty());

        memberService.changeStatus(deactivation);

        verifyNoInteractions(authVersionStore, membershipService, securityAuditService);
    }

    /**
     * Verifies a user deactivating themselves is refused and audited as {@code SELF_DEACTIVATION} before anything is
     * written.
     */
    @Test
    void refusesSelfDeactivation() {
        MemberChange self = change(changedBy, MembershipStatus.DEACTIVATED);

        assertCrateoFailure(() -> memberService.changeStatus(self), AuthErrorCode.CANNOT_DEACTIVATE_SELF,
                DETAIL_CANNOT_DEACTIVATE_SELF);
        verify(securityAuditService).audit(new AuditEntry(AuditAction.DEACTIVATE_MEMBER,
                AuditOutcome.SELF_DEACTIVATION, changedBy, businessId, CLIENT_IP));
        verifyNoInteractions(memberRecordService, authVersionStore, membershipService);
    }

    /**
     * Verifies the business's last owner is refused, audited as {@code LAST_OWNER}, and nothing follows.
     */
    @Test
    void auditsLastOwnerRefusal() {
        CrateoException lastOwner = new CrateoException(AuthErrorCode.LAST_OWNER, DETAIL_LAST_OWNER);
        when(memberRecordService.deactivate(deactivation)).thenThrow(lastOwner);

        assertThat(catchThrowable(() -> memberService.changeStatus(deactivation))).isSameAs(lastOwner);
        verify(securityAuditService).audit(entry(AuditAction.DEACTIVATE_MEMBER, AuditOutcome.LAST_OWNER));
        verifyNoInteractions(authVersionStore, membershipService);
    }

    /**
     * Verifies deactivating a non-member is refused and audited as {@code MEMBER_NOT_FOUND}.
     */
    @Test
    void auditsDeactivatingNonMember() {
        CrateoException notFound = new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL_MEMBER_NOT_FOUND);
        when(memberRecordService.deactivate(deactivation)).thenThrow(notFound);

        assertThat(catchThrowable(() -> memberService.changeStatus(deactivation))).isSameAs(notFound);
        verify(securityAuditService).audit(entry(AuditAction.DEACTIVATE_MEMBER, AuditOutcome.MEMBER_NOT_FOUND));
        verifyNoInteractions(authVersionStore, membershipService);
    }

    /**
     * Verifies any other failure of the write reaches the caller unchanged and unaudited.
     */
    @Test
    void rethrowsOtherFailureWithoutAudit() {
        CrateoException other = new CrateoException(CommonErrorCode.VALIDATION_FAILED, OTHER_FAILURE);
        when(memberRecordService.deactivate(deactivation)).thenThrow(other);

        assertThat(catchThrowable(() -> memberService.changeStatus(deactivation))).isSameAs(other);
        verifyNoInteractions(securityAuditService, authVersionStore, membershipService);
    }

    /**
     * Verifies a reactivation audits {@code SUCCESS}, then drops the member's cached access, without raising their
     * authorization version.
     */
    @Test
    void reactivatesThenEvictsAccess() {
        when(memberRecordService.reactivate(reactivation)).thenReturn(true);

        memberService.changeStatus(reactivation);

        InOrder order = inOrder(memberRecordService, securityAuditService, membershipService);
        order.verify(memberRecordService).reactivate(reactivation);
        order.verify(securityAuditService).audit(entry(AuditAction.REACTIVATE_MEMBER, AuditOutcome.SUCCESS));
        order.verify(membershipService).evictAccess(userId);
        verifyNoInteractions(authVersionStore);
    }

    /**
     * Verifies reactivating a member already active, including the caller themselves, does nothing more.
     */
    @Test
    void reactivatingActiveMemberIsNoOp() {
        MemberChange self = change(changedBy, MembershipStatus.ACTIVE);
        when(memberRecordService.reactivate(any())).thenReturn(false);

        memberService.changeStatus(reactivation);
        memberService.changeStatus(self);

        verifyNoInteractions(authVersionStore, membershipService, securityAuditService);
    }

    /**
     * Verifies reactivating a non-member is refused and audited as {@code MEMBER_NOT_FOUND}.
     */
    @Test
    void auditsReactivatingNonMember() {
        CrateoException notFound = new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL_MEMBER_NOT_FOUND);
        when(memberRecordService.reactivate(reactivation)).thenThrow(notFound);

        assertThat(catchThrowable(() -> memberService.changeStatus(reactivation))).isSameAs(notFound);
        verify(securityAuditService).audit(entry(AuditAction.REACTIVATE_MEMBER, AuditOutcome.MEMBER_NOT_FOUND));
        verifyNoInteractions(membershipService);
    }

    /**
     * Verifies new roles are checked against InventoryModule and written, then the member's authorization version is
     * raised, their cached access dropped, and {@code SUCCESS} audited.
     */
    @Test
    void changesRolesThenRevokesAccess() {
        stubActive(ikejaId);
        when(memberRecordService.changeRoles(rolesChange)).thenReturn(OptionalLong.of(AUTH_VERSION));

        memberService.changeRoles(rolesChange);

        InOrder order = inOrder(inventoryQueryApi, memberRecordService, authVersionStore, membershipService,
                securityAuditService);
        order.verify(inventoryQueryApi).findActiveLocations(new ActiveLocationsQuery(businessId, Set.of(ikejaId)));
        order.verify(memberRecordService).changeRoles(rolesChange);
        order.verify(authVersionStore).raise(userId, AUTH_VERSION);
        order.verify(membershipService).evictAccess(userId);
        order.verify(securityAuditService).audit(entry(AuditAction.CHANGE_MEMBER_ROLES, AuditOutcome.SUCCESS));
    }

    /**
     * Verifies roles equal to the held ones do nothing more: no version raise, eviction or audit.
     */
    @Test
    void unchangedRolesAreNoOp() {
        stubActive(ikejaId);
        when(memberRecordService.changeRoles(rolesChange)).thenReturn(OptionalLong.empty());

        memberService.changeRoles(rolesChange);

        verifyNoInteractions(authVersionStore, membershipService, securityAuditService);
    }

    /**
     * Verifies roles breaking a role rule are refused before InventoryModule is asked or anything is written; each
     * rule is tested in {@code RoleSetValidatorTest}.
     */
    @Test
    void refusesInvalidRolesBeforeWrite() {
        MemberRolesChange invalid = rolesChange(new RoleReq(null, Role.MANAGER));

        assertValidationFailure(() -> memberService.changeRoles(invalid),
                String.format(DETAIL_LOCATION_REQUIRED, Role.MANAGER));
        verifyNoInteractions(inventoryQueryApi, memberRecordService, securityAuditService);
    }

    /**
     * Verifies a location InventoryModule didn't confirm is refused before anything is written.
     */
    @Test
    void refusesUnknownLocationBeforeWrite() {
        stubActive();

        assertValidationFailure(() -> memberService.changeRoles(rolesChange), DETAIL_UNKNOWN_LOCATIONS);
        verifyNoInteractions(memberRecordService, securityAuditService);
    }

    /**
     * Verifies demoting the business's last owner is refused, audited as {@code LAST_OWNER}, and nothing follows.
     */
    @Test
    void auditsDemotingLastOwner() {
        stubActive(ikejaId);
        CrateoException lastOwner = new CrateoException(AuthErrorCode.LAST_OWNER, DETAIL_LAST_OWNER_DEMOTED);
        when(memberRecordService.changeRoles(rolesChange)).thenThrow(lastOwner);

        assertThat(catchThrowable(() -> memberService.changeRoles(rolesChange))).isSameAs(lastOwner);
        verify(securityAuditService).audit(entry(AuditAction.CHANGE_MEMBER_ROLES, AuditOutcome.LAST_OWNER));
        verifyNoInteractions(authVersionStore, membershipService);
    }

    /**
     * Verifies changing a non-member's roles is refused and audited as {@code MEMBER_NOT_FOUND}.
     */
    @Test
    void auditsChangingNonMembersRoles() {
        stubActive(ikejaId);
        CrateoException notFound = new CrateoException(CommonErrorCode.NOT_FOUND, DETAIL_MEMBER_NOT_FOUND);
        when(memberRecordService.changeRoles(rolesChange)).thenThrow(notFound);

        assertThat(catchThrowable(() -> memberService.changeRoles(rolesChange))).isSameAs(notFound);
        verify(securityAuditService).audit(entry(AuditAction.CHANGE_MEMBER_ROLES, AuditOutcome.MEMBER_NOT_FOUND));
        verifyNoInteractions(authVersionStore, membershipService);
    }

    /**
     * Builds the change giving the test's member {@code roles}, by the caller in the business.
     *
     * @param roles the new roles
     * @return the change
     */
    private MemberRolesChange rolesChange(RoleReq... roles) {
        return new MemberRolesChange(userId, List.of(roles), changedBy, businessId, CLIENT_IP);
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
     * Builds a change of {@code member} to {@code status} by the caller in the business.
     *
     * @param member the member
     * @param status the new status
     * @return the change
     */
    private MemberChange change(UUID member, MembershipStatus status) {
        return new MemberChange(member, status, changedBy, businessId, CLIENT_IP);
    }

    /**
     * Builds the sync audit entry of {@code action} and {@code outcome} by the caller in the business.
     *
     * @param action  the action
     * @param outcome the outcome
     * @return the entry
     */
    private AuditEntry entry(AuditAction action, AuditOutcome outcome) {
        return new AuditEntry(action, outcome, changedBy, businessId, CLIENT_IP);
    }
}
