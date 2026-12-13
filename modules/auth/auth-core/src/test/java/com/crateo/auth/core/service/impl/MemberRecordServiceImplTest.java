package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.constant.MemberConstants.DETAIL_LAST_OWNER;
import static com.crateo.auth.core.constant.MemberConstants.DETAIL_MEMBER_NOT_FOUND;
import static com.crateo.auth.core.constant.MemberConstants.MSG_MEMBER_USER_MISSING;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.MemberChange;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Unit tests for {@code MemberRecordServiceImpl} with the repositories mocked: the last-owner check on the locked
 * owners, the status change, the authorization version raise, and telling a member who already has the status apart
 * from a non-member.
 */
class MemberRecordServiceImplTest {

    private static final int ONE_ROW = 1;
    private static final String OWNER = Role.OWNER.name();
    private static final String ACTIVE = MembershipStatus.ACTIVE.name();
    private static final String DEACTIVATED = MembershipStatus.DEACTIVATED.name();

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MemberRecordServiceImpl memberRecordService =
            new MemberRecordServiceImpl(CLOCK, appUserRepo, membershipRepo);

    private final UUID userId = Ids.newId();
    private final UUID ownerId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final MemberChange deactivation =
            new MemberChange(userId, MembershipStatus.DEACTIVATED, ownerId, businessId, CLIENT_IP);
    private final MemberChange reactivation =
            new MemberChange(userId, MembershipStatus.ACTIVE, ownerId, businessId, CLIENT_IP);

    /**
     * Verifies deactivating a member of a business with one other owner locks the owners, deactivates the member,
     * raises their authorization version and returns it.
     */
    @Test
    void deactivatesAndRaisesAuthVersion() {
        stubOwners(ownerId);
        stubDeactivated(ONE_ROW);
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        assertThat(memberRecordService.deactivate(deactivation)).hasValue(AUTH_VERSION);

        InOrder order = inOrder(membershipRepo, appUserRepo);
        order.verify(membershipRepo).lockByRole(OWNER, ACTIVE, businessId);
        order.verify(membershipRepo).changeStatus(DEACTIVATED, NOW, ACTIVE, userId, businessId);
        order.verify(appUserRepo).raiseAuthVersion(userId, NOW);
        order.verify(appUserRepo).findAuthVersionById(userId);
        verify(membershipRepo, never()).findStatus(any(), any());
    }

    /**
     * Verifies an owner can be deactivated while another active owner remains.
     */
    @Test
    void deactivatesOwnerWhenAnotherRemains() {
        stubOwners(ownerId, userId);
        stubDeactivated(ONE_ROW);
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.of(AUTH_VERSION));

        assertThat(memberRecordService.deactivate(deactivation)).hasValue(AUTH_VERSION);
    }

    /**
     * Verifies the business's only active owner is refused before anything is written.
     */
    @Test
    void refusesLastOwner() {
        stubOwners(userId);

        assertCrateoFailure(() -> memberRecordService.deactivate(deactivation), AuthErrorCode.LAST_OWNER,
                DETAIL_LAST_OWNER);
        verify(membershipRepo, never()).changeStatus(any(), any(), any(), any(), any());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies deactivating a member already deactivated returns empty and raises nothing.
     */
    @Test
    void deactivatingDeactivatedMemberChangesNothing() {
        stubOwners(ownerId);
        stubDeactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.of(DEACTIVATED));

        assertThat(memberRecordService.deactivate(deactivation)).isEqualTo(OptionalLong.empty());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies deactivating a user with no membership in the business is refused as {@code COMMON_NOT_FOUND}.
     */
    @Test
    void refusesDeactivatingNonMember() {
        stubOwners(ownerId);
        stubDeactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.empty());

        assertCrateoFailure(() -> memberRecordService.deactivate(deactivation), CommonErrorCode.NOT_FOUND,
                DETAIL_MEMBER_NOT_FOUND);
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies a member with no account row, which can't happen since users are never deleted, fails loudly.
     */
    @Test
    void failsWhenMemberHasNoAccount() {
        stubOwners(ownerId);
        stubDeactivated(ONE_ROW);
        when(appUserRepo.findAuthVersionById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memberRecordService.deactivate(deactivation))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_MEMBER_USER_MISSING, userId));
    }

    /**
     * Verifies reactivating a deactivated member changes their status and returns {@code true}.
     */
    @Test
    void reactivatesMember() {
        stubReactivated(ONE_ROW);

        assertThat(memberRecordService.reactivate(reactivation)).isTrue();
        verify(membershipRepo, never()).findStatus(any(), any());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies reactivating a member already active returns {@code false}.
     */
    @Test
    void reactivatingActiveMemberChangesNothing() {
        stubReactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.of(ACTIVE));

        assertThat(memberRecordService.reactivate(reactivation)).isFalse();
    }

    /**
     * Verifies reactivating a user with no membership in the business is refused as {@code COMMON_NOT_FOUND}.
     */
    @Test
    void refusesReactivatingNonMember() {
        stubReactivated(NO_ROWS_CHANGED);
        when(membershipRepo.findStatus(userId, businessId)).thenReturn(Optional.empty());

        assertCrateoFailure(() -> memberRecordService.reactivate(reactivation), CommonErrorCode.NOT_FOUND,
                DETAIL_MEMBER_NOT_FOUND);
    }

    /**
     * Stubs the business's locked active owners as memberships of {@code owners}.
     *
     * @param owners the owners' user IDs
     */
    private void stubOwners(UUID... owners) {
        List<Membership> memberships = Arrays.stream(owners)
                .map(owner -> new Membership(Ids.newId(), businessId, owner, NOW))
                .toList();
        when(membershipRepo.lockByRole(OWNER, ACTIVE, businessId)).thenReturn(memberships);
    }

    /**
     * Stubs the change from {@code ACTIVE} to {@code DEACTIVATED} to change {@code rows} rows.
     *
     * @param rows the rows changed
     */
    private void stubDeactivated(int rows) {
        when(membershipRepo.changeStatus(DEACTIVATED, NOW, ACTIVE, userId, businessId)).thenReturn(rows);
    }

    /**
     * Stubs the change from {@code DEACTIVATED} to {@code ACTIVE} to change {@code rows} rows.
     *
     * @param rows the rows changed
     */
    private void stubReactivated(int rows) {
        when(membershipRepo.changeStatus(ACTIVE, NOW, DEACTIVATED, userId, businessId)).thenReturn(rows);
    }
}
