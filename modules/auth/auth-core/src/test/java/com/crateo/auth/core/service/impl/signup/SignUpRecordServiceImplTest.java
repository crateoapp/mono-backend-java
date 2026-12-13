package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.signup.SignUpConstants.FIRST_ATTEMPT;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MSG_SIGN_UP_CLAIM_LOST;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.model.signup.NewSignUp;
import com.crateo.auth.core.model.signup.SignUpOpenedEvent;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Unit tests for {@code SignUpRecordServiceImpl} with the repositories and event publisher mocked: what {@code open}
 * writes and publishes, the Owner membership {@code createOwner} writes, and the conditional move {@code advance}
 * makes.
 */
class SignUpRecordServiceImplTest {

    private static final int ONE_ROW = 1;
    private static final NewSignUp NEW_SIGN_UP = new NewSignUp(BUSINESS_NAME, identity(EMAIL), PASSWORD_HASH);

    private final SignUpRepo signUpRepo = mock(SignUpRepo.class);
    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MembershipRoleRepo membershipRoleRepo = mock(MembershipRoleRepo.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final SignUpRecordServiceImpl signUpRecordService = new SignUpRecordServiceImpl(CLOCK, signUpRepo,
            appUserRepo, membershipRepo, membershipRoleRepo, eventPublisher);

    private final SignUp signUp = claimedSignUp();

    /**
     * Verifies an email that already has an account writes and publishes nothing and returns empty.
     */
    @Test
    void writesNothingWhenEmailTaken() {
        when(appUserRepo.existsByEmail(EMAIL)).thenReturn(true);

        assertThat(signUpRecordService.open(NEW_SIGN_UP)).isEmpty();
        verify(appUserRepo, never()).saveAndFlush(any());
        verifyNoInteractions(signUpRepo, eventPublisher);
    }

    /**
     * Verifies {@code open} flushes the unverified user before saving the sign-up that references it, publishes the
     * sign-up's {@code SignUpOpenedEvent}, and returns the user's ID.
     */
    @Test
    void opensUserThenSignUpAndPublishes() {
        InOrder inOrder = inOrder(appUserRepo, signUpRepo, eventPublisher);

        Optional<UUID> userId = signUpRecordService.open(NEW_SIGN_UP);

        ArgumentCaptor<AppUser> appUser = ArgumentCaptor.forClass(AppUser.class);
        ArgumentCaptor<SignUp> saved = ArgumentCaptor.forClass(SignUp.class);
        inOrder.verify(appUserRepo).saveAndFlush(appUser.capture());
        inOrder.verify(signUpRepo).save(saved.capture());
        inOrder.verify(eventPublisher).publishEvent(new SignUpOpenedEvent(saved.getValue().getId()));
        assertThat(userId).contains(appUser.getValue().getId());
        assertThat(appUser.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(appUser.getValue().getPasswordHash()).isEqualTo(PASSWORD_HASH);
        assertThat(appUser.getValue().getEmailVerifiedAt()).isNull();
        assertThat(saved.getValue().getUserId()).isEqualTo(appUser.getValue().getId());
        assertThat(saved.getValue().getBusinessName()).isEqualTo(BUSINESS_NAME);
        assertThat(saved.getValue().getStatus()).isEqualTo(SignUpStatus.USER_CREATED);
        assertThat(saved.getValue().getNextAttemptAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getBusinessId()).isNotIn(saved.getValue().getId(), appUser.getValue().getId());
    }

    /**
     * Verifies {@code createOwner} flushes the membership before its {@code OWNER} role at every location, then
     * moves the sign-up from {@code LOCATION_CREATED} to {@code MEMBERSHIP_CREATED}.
     */
    @Test
    void createsOwnerMembershipAndAdvances() {
        when(signUpRepo.advance(signUp.getId(), SignUpStatus.MEMBERSHIP_CREATED.name(), NOW,
                SignUpStatus.LOCATION_CREATED.name(), FIRST_ATTEMPT)).thenReturn(ONE_ROW);
        InOrder inOrder = inOrder(membershipRepo, membershipRoleRepo, signUpRepo);

        assertThat(signUpRecordService.createOwner(signUp)).isEqualTo(SignUpStatus.MEMBERSHIP_CREATED);

        ArgumentCaptor<Membership> membership = ArgumentCaptor.forClass(Membership.class);
        ArgumentCaptor<MembershipRole> role = ArgumentCaptor.forClass(MembershipRole.class);
        inOrder.verify(membershipRepo).saveAndFlush(membership.capture());
        inOrder.verify(membershipRoleRepo).save(role.capture());
        inOrder.verify(signUpRepo).advance(signUp.getId(), SignUpStatus.MEMBERSHIP_CREATED.name(), NOW,
                SignUpStatus.LOCATION_CREATED.name(), FIRST_ATTEMPT);
        assertThat(membership.getValue().getBusinessId()).isEqualTo(signUp.getBusinessId());
        assertThat(membership.getValue().getUserId()).isEqualTo(signUp.getUserId());
        assertThat(role.getValue().getMembershipId()).isEqualTo(membership.getValue().getId());
        assertThat(role.getValue().getBusinessId()).isEqualTo(signUp.getBusinessId());
        assertThat(role.getValue().getLocationId()).isEqualTo(ALL_LOCATIONS_ID);
        assertThat(role.getValue().getRole()).isEqualTo(Role.OWNER);
    }

    /**
     * Verifies {@code advance} returns the status reached when the conditional move changed the row.
     */
    @Test
    void advanceReturnsStatusReached() {
        when(signUpRepo.advance(signUp.getId(), SignUpStatus.BUSINESS_CREATED.name(), NOW,
                SignUpStatus.USER_CREATED.name(), FIRST_ATTEMPT)).thenReturn(ONE_ROW);

        assertThat(signUpRecordService.advance(signUp, SignUpStatus.USER_CREATED, SignUpStatus.BUSINESS_CREATED))
                .isEqualTo(SignUpStatus.BUSINESS_CREATED);
    }

    /**
     * Verifies {@code advance} throws {@code IllegalStateException} when the run lost its claim and the move changed
     * no row.
     */
    @Test
    void advanceThrowsWhenClaimLost() {
        when(signUpRepo.advance(any(), anyString(), any(), anyString(), anyInt())).thenReturn(NO_ROWS_CHANGED);

        assertThatThrownBy(() -> signUpRecordService.advance(signUp, SignUpStatus.USER_CREATED,
                SignUpStatus.BUSINESS_CREATED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_SIGN_UP_CLAIM_LOST, signUp.getId(), SignUpStatus.BUSINESS_CREATED));
    }

    /**
     * Returns a sign-up as its first run read it after the claim.
     *
     * @return the claimed sign-up
     */
    private static SignUp claimedSignUp() {
        SignUp claimed = mock(SignUp.class);
        when(claimed.getId()).thenReturn(Ids.newId());
        when(claimed.getUserId()).thenReturn(Ids.newId());
        when(claimed.getBusinessId()).thenReturn(Ids.newId());
        when(claimed.getAttempts()).thenReturn(FIRST_ATTEMPT);
        return claimed;
    }
}
