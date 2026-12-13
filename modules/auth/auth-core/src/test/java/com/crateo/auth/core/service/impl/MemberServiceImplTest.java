package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.constant.MemberConstants.DETAIL_CANNOT_DEACTIVATE_SELF;
import static com.crateo.auth.core.constant.MemberConstants.DETAIL_LAST_OWNER;
import static com.crateo.auth.core.constant.MemberConstants.DETAIL_MEMBER_NOT_FOUND;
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
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.MemberChange;
import com.crateo.auth.core.service.MemberRecordService;
import com.crateo.auth.core.service.MembershipService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.OptionalLong;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Unit tests for {@code MemberServiceImpl} with every collaborator mocked: deactivating and reactivating, the steps
 * after each change, the no-op when the member already has the status, and each refusal and its audit.
 */
class MemberServiceImplTest {

    private static final String OTHER_FAILURE = "Something else failed";

    private final AuthVersionStore authVersionStore = mock(AuthVersionStore.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final MemberRecordService memberRecordService = mock(MemberRecordService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final MemberServiceImpl memberService = new MemberServiceImpl(authVersionStore, membershipService,
            memberRecordService, securityAuditService);

    private final UUID userId = Ids.newId();
    private final UUID changedBy = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final MemberChange deactivation = change(userId, MembershipStatus.DEACTIVATED);
    private final MemberChange reactivation = change(userId, MembershipStatus.ACTIVE);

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
