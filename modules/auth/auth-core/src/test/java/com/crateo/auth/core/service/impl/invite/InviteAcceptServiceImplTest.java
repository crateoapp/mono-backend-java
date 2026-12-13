package com.crateo.auth.core.service.impl.invite;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.appUser;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_ACCOUNT_FIELD_REQUIRED;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_ALREADY_MEMBER;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_INVITE_NOT_PENDING;
import static com.crateo.auth.core.constant.invite.InviteConstants.DETAIL_MEMBER_DEACTIVATED;
import static com.crateo.auth.core.constant.password.PasswordConstants.FIELD_PASSWORD;
import static com.crateo.auth.core.constant.security.RateLimitConstants.DETAIL_TOO_MANY_ATTEMPTS;
import static com.crateo.platform.contracts.Constants.FIELD_FIRST_NAME;
import static com.crateo.platform.contracts.Constants.FIELD_LAST_NAME;
import static com.crateo.verification.api.VerificationApiConstants.DETAIL_TOKEN_INVALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.dto.request.invite.AcceptInviteReq;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.InvitationStatus;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.invite.AccountSetup;
import com.crateo.auth.core.model.invite.InviteInspection;
import com.crateo.auth.core.model.invite.PendingInvite;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.invite.InviteRecordService;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.UseInviteCommand;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.CheckChallengeResult;
import com.crateo.verification.api.dto.result.UseInviteResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DuplicateKeyException;

/**
 * Unit tests for {@code InviteAcceptServiceImpl} with every collaborator mocked: inspecting a link, accepting as a
 * new, unverified or verified user, each refusal and its audit entry, and recovering from a unique-key clash.
 */
class InviteAcceptServiceImplTest {

    private static final String TOKEN = "invite-token";
    private static final String CLASH = "Duplicate entry";
    private static final String UNAVAILABLE = "Verification is unavailable";
    private static final String PADDED_FORMAT = " %s ";
    private static final Instant EXPIRES_AT = NOW.plus(Duration.ofDays(7));
    private static final AcceptInviteReq FULL_REQUEST =
            new AcceptInviteReq(TOKEN, FIRST_NAME, LAST_NAME, OTHER_NAMES, NEW_PASSWORD);
    private static final AcceptInviteReq TOKEN_ONLY_REQUEST = new AcceptInviteReq(TOKEN, null, null, null, null);
    private static final AccountSetup ACCOUNT_SETUP =
            new AccountSetup(new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL), PASSWORD_HASH);

    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final InviteRecordService inviteRecordService = mock(InviteRecordService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final PasswordEncoderService passwordEncoderService = mock(PasswordEncoderService.class);
    private final InviteAcceptServiceImpl inviteAcceptService = new InviteAcceptServiceImpl(customerApi, appUserRepo,
            invitationRepo, membershipRepo, verificationApi, rateLimitService, membershipService,
            inviteRecordService, securityAuditService, passwordEncoderService);

    private final UUID inviteId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final PendingInvite invite = new PendingInvite(inviteId, businessId, EMAIL);

    /**
     * Verifies {@code inspect} of a valid link, after checking the IP limit, returns the token's expiry, the
     * business's name, the invite's email and whether a verified account has it, reading in the system scope.
     */
    @Test
    void inspectsValidLink() {
        when(verificationApi.checkToken(new TokenCheckQuery(VerificationPurpose.INVITE, TOKEN)))
                .thenReturn(CheckChallengeResult.accepted(inviteId, EXPIRES_AT));
        stubPending(invite);
        when(customerApi.getBusiness(new BusinessQuery(businessId)))
                .thenReturn(new BusinessResult(businessId, BUSINESS_NAME));
        when(appUserRepo.existsVerifiedByEmail(EMAIL)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return true;
        });

        Optional<InviteInspection> inspection = inviteAcceptService.inspect(TOKEN, CLIENT_IP);

        assertThat(inspection).contains(new InviteInspection(EXPIRES_AT, BUSINESS_NAME, EMAIL, true));
        verify(rateLimitService).requireIpAllowed(RateLimitScope.INVITE_ACCEPT, CLIENT_IP);
    }

    /**
     * Verifies {@code inspect} of a link VerificationModule refuses is empty, reading nothing else.
     */
    @Test
    void inspectsRefusedLinkAsEmpty() {
        when(verificationApi.checkToken(new TokenCheckQuery(VerificationPurpose.INVITE, TOKEN)))
                .thenReturn(CheckChallengeResult.refused());

        assertThat(inviteAcceptService.inspect(TOKEN, CLIENT_IP)).isEmpty();
        verifyNoInteractions(invitationRepo, customerApi, appUserRepo);
    }

    /**
     * Verifies {@code inspect} of a valid link whose invite is no longer pending is empty, without reading the
     * business or the account.
     */
    @Test
    void inspectsLinkOfSettledInviteAsEmpty() {
        when(verificationApi.checkToken(new TokenCheckQuery(VerificationPurpose.INVITE, TOKEN)))
                .thenReturn(CheckChallengeResult.accepted(inviteId, EXPIRES_AT));
        stubPending(null);

        assertThat(inviteAcceptService.inspect(TOKEN, CLIENT_IP)).isEmpty();
        verifyNoInteractions(customerApi, appUserRepo);
    }

    /**
     * Verifies an email with no account joins as a new user, in the business scope, with the trimmed names and the
     * hashed password, then drops the user's cached access and audits {@code SUCCESS}.
     */
    @Test
    void acceptsAsNewUser() {
        stubUsedAndPending();
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        AcceptInviteReq padded = new AcceptInviteReq(TOKEN, String.format(PADDED_FORMAT, FIRST_NAME),
                String.format(PADDED_FORMAT, LAST_NAME), OTHER_NAMES, NEW_PASSWORD);
        when(inviteRecordService.acceptAsNewUser(invite, ACCOUNT_SETUP)).thenAnswer(call -> inBusiness(userId));
        when(membershipService.evictAccess(userId)).thenReturn(true);

        assertThat(inviteAcceptService.accept(padded, CLIENT_IP)).isEqualTo(businessId);

        verify(rateLimitService).requireIpAllowed(RateLimitScope.INVITE_ACCEPT, CLIENT_IP);
        verifyNoInteractions(membershipRepo);
        verifyAudit(AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Verifies an unverified account that isn't a member joins with the names and password sent.
     */
    @Test
    void acceptsAsUnverifiedUser() {
        stubUsedAndPending();
        stubUser(appUser(userId, null));
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(inviteRecordService.acceptAsUnverifiedUser(userId, invite, ACCOUNT_SETUP))
                .thenAnswer(call -> inBusiness(userId));
        when(membershipService.evictAccess(userId)).thenReturn(true);

        assertThat(inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP)).isEqualTo(businessId);

        verifyAudit(AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Verifies a verified account that isn't a member joins with the token alone, hashing no password.
     */
    @Test
    void acceptsAsVerifiedUser() {
        stubUsedAndPending();
        stubUser(appUser(userId, NOW));
        when(inviteRecordService.acceptAsMember(invite, userId)).thenAnswer(call -> inBusiness(userId));
        when(membershipService.evictAccess(userId)).thenReturn(true);

        assertThat(inviteAcceptService.accept(TOKEN_ONLY_REQUEST, CLIENT_IP)).isEqualTo(businessId);

        verifyNoInteractions(passwordEncoderService);
        verifyAudit(AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Verifies an accept still succeeds, and is audited {@code SUCCESS}, when the cached access can't be dropped.
     */
    @Test
    void acceptsWhenCachedAccessStays() {
        stubUsedAndPending();
        stubUser(appUser(userId, NOW));
        when(inviteRecordService.acceptAsMember(invite, userId)).thenReturn(userId);
        when(membershipService.evictAccess(userId)).thenReturn(false);

        assertThat(inviteAcceptService.accept(TOKEN_ONLY_REQUEST, CLIENT_IP)).isEqualTo(businessId);

        verifyAudit(AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Verifies an accept over the IP limit is refused before the token is used.
     */
    @Test
    void refusesOverIpLimit() {
        doThrow(new CrateoException(CommonErrorCode.RATE_LIMITED, DETAIL_TOO_MANY_ATTEMPTS))
                .when(rateLimitService).requireIpAllowed(RateLimitScope.INVITE_ACCEPT, CLIENT_IP);

        assertCrateoFailure(() -> inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP), CommonErrorCode.RATE_LIMITED,
                DETAIL_TOO_MANY_ATTEMPTS);
        verifyNoInteractions(verificationApi, inviteRecordService, securityAuditService);
    }

    /**
     * Verifies a token VerificationModule refuses is audited {@code VERIFICATION_TOKEN_INVALID} and rethrown.
     */
    @Test
    void refusesInvalidToken() {
        when(verificationApi.useInvite(new UseInviteCommand(TOKEN)))
                .thenThrow(new CrateoException(VerificationErrorCode.TOKEN_INVALID, DETAIL_TOKEN_INVALID));

        assertCrateoFailure(() -> inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP),
                VerificationErrorCode.TOKEN_INVALID, DETAIL_TOKEN_INVALID);
        verifyAudit(AuditOutcome.VERIFICATION_TOKEN_INVALID, null, null);
        verifyNoInteractions(invitationRepo, inviteRecordService);
    }

    /**
     * Verifies any other failure to use the token is rethrown without an audit entry.
     */
    @Test
    void rethrowsOtherTokenFailure() {
        when(verificationApi.useInvite(new UseInviteCommand(TOKEN)))
                .thenThrow(new CrateoException(CommonErrorCode.MODULE_UNAVAILABLE, UNAVAILABLE));

        assertCrateoFailure(() -> inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP),
                CommonErrorCode.MODULE_UNAVAILABLE, UNAVAILABLE);
        verifyNoInteractions(securityAuditService, invitationRepo);
    }

    /**
     * Verifies a used token whose invite is no longer pending gets the refused-token error and audit entry.
     */
    @Test
    void refusesTokenOfSettledInvite() {
        when(verificationApi.useInvite(new UseInviteCommand(TOKEN))).thenReturn(new UseInviteResult(inviteId));
        stubPending(null);

        assertCrateoFailure(() -> inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP),
                VerificationErrorCode.TOKEN_INVALID, DETAIL_TOKEN_INVALID);
        verifyAudit(AuditOutcome.VERIFICATION_TOKEN_INVALID, null, null);
        verifyNoInteractions(inviteRecordService);
    }

    /**
     * Verifies an account that is already a member, active or deactivated, is refused and audited, after the token
     * is used and before anything is written.
     *
     * @param status    the account's membership status in the business
     * @param errorCode the expected error
     * @param detail    the expected detail
     * @param outcome   the expected audit outcome
     */
    @ParameterizedTest
    @MethodSource("memberRefusals")
    void refusesExistingMember(String status, AuthErrorCode errorCode, String detail, AuditOutcome outcome) {
        stubUsedAndPending();
        stubUser(appUser(userId, NOW));
        stubMembership(status);

        assertCrateoFailure(() -> inviteAcceptService.accept(TOKEN_ONLY_REQUEST, CLIENT_IP), errorCode, detail);
        verifyAudit(outcome, userId, businessId);
        verifyNoInteractions(inviteRecordService);
    }

    /**
     * Verifies a new or unverified account missing a name or the password is refused with the field named, after the
     * token is used and before anything is written.
     *
     * @param request the request as sent
     * @param field   the missing field
     */
    @ParameterizedTest
    @MethodSource("missingAccountFields")
    void refusesMissingAccountField(AcceptInviteReq request, String field) {
        stubUsedAndPending();
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertCrateoFailure(() -> inviteAcceptService.accept(request, CLIENT_IP), CommonErrorCode.VALIDATION_FAILED,
                String.format(DETAIL_ACCOUNT_FIELD_REQUIRED, field));
        verify(verificationApi).useInvite(new UseInviteCommand(TOKEN));
        verifyNoInteractions(inviteRecordService, securityAuditService);
    }

    /**
     * Verifies an invite that stops being pending during the write is audited {@code INVITE_NOT_PENDING} and the
     * refusal rethrown.
     */
    @Test
    void refusesInviteSettledDuringWrite() {
        stubUsedAndPending();
        stubUser(appUser(userId, NOW));
        when(inviteRecordService.acceptAsMember(invite, userId))
                .thenThrow(new CrateoException(AuthErrorCode.INVITE_NOT_PENDING, DETAIL_INVITE_NOT_PENDING));

        assertCrateoFailure(() -> inviteAcceptService.accept(TOKEN_ONLY_REQUEST, CLIENT_IP),
                AuthErrorCode.INVITE_NOT_PENDING, DETAIL_INVITE_NOT_PENDING);
        verifyAudit(AuditOutcome.INVITE_NOT_PENDING, null, businessId);
        verifyNoInteractions(membershipService);
    }

    /**
     * Verifies any other failure of the write is rethrown without an audit entry.
     */
    @Test
    void rethrowsOtherWriteFailure() {
        stubUsedAndPending();
        stubUser(appUser(userId, NOW));
        when(inviteRecordService.acceptAsMember(invite, userId))
                .thenThrow(new CrateoException(CommonErrorCode.MODULE_UNAVAILABLE, UNAVAILABLE));

        assertCrateoFailure(() -> inviteAcceptService.accept(TOKEN_ONLY_REQUEST, CLIENT_IP),
                CommonErrorCode.MODULE_UNAVAILABLE, UNAVAILABLE);
        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies a clash for a known account is refused as {@code AUTH_ALREADY_MEMBER}, keeping the clash as the cause,
     * without a retry.
     */
    @Test
    void refusesClashOfKnownUserAsMember() {
        stubUsedAndPending();
        stubUser(appUser(userId, NOW));
        DuplicateKeyException clash = new DuplicateKeyException(CLASH);
        when(inviteRecordService.acceptAsMember(invite, userId)).thenThrow(clash);

        assertAlreadyMember(TOKEN_ONLY_REQUEST, clash);
        verify(inviteRecordService).acceptAsMember(invite, userId);
        verifyAudit(AuditOutcome.ALREADY_MEMBER, userId, businessId);
    }

    /**
     * Verifies a clash for a new user with no account found afterwards rethrows the clash, unaudited.
     */
    @Test
    void rethrowsClashWithoutAccount() {
        stubUsedAndPending();
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        DuplicateKeyException clash = new DuplicateKeyException(CLASH);
        when(inviteRecordService.acceptAsNewUser(invite, ACCOUNT_SETUP)).thenThrow(clash);

        assertThat(catchThrowable(() -> inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP))).isSameAs(clash);
        verifyNoInteractions(securityAuditService);
    }

    /**
     * Verifies a clash for a new user whose account was created meanwhile retries once against that account and
     * succeeds.
     */
    @Test
    void joinsAccountCreatedDuringAccept() {
        stubNewUserClash(new DuplicateKeyException(CLASH));
        when(inviteRecordService.acceptAsMember(invite, userId)).thenAnswer(call -> inBusiness(userId));
        when(membershipService.evictAccess(userId)).thenReturn(true);

        assertThat(inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP)).isEqualTo(businessId);

        verifyAudit(AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Verifies a retry that clashes again is refused as {@code AUTH_ALREADY_MEMBER} for the account created
     * meanwhile, with no further retry.
     */
    @Test
    void refusesSecondClashAsMember() {
        stubNewUserClash(new DuplicateKeyException(CLASH));
        DuplicateKeyException retryClash = new DuplicateKeyException(CLASH);
        when(inviteRecordService.acceptAsMember(invite, userId)).thenThrow(retryClash);

        assertAlreadyMember(FULL_REQUEST, retryClash);
        verify(inviteRecordService).acceptAsMember(invite, userId);
        verifyAudit(AuditOutcome.ALREADY_MEMBER, userId, businessId);
    }

    /**
     * Verifies the account created meanwhile is refused, without a retry, when it already joined the business.
     */
    @Test
    void refusesAccountCreatedDuringAcceptThatJoined() {
        stubNewUserClash(new DuplicateKeyException(CLASH));
        stubMembership(MembershipStatus.DEACTIVATED.name());

        assertCrateoFailure(() -> inviteAcceptService.accept(FULL_REQUEST, CLIENT_IP),
                AuthErrorCode.MEMBER_DEACTIVATED, DETAIL_MEMBER_DEACTIVATED);
        verify(inviteRecordService, never()).acceptAsMember(any(), any());
        verifyAudit(AuditOutcome.MEMBER_DEACTIVATED, userId, businessId);
    }

    /**
     * Returns each membership status, with the error and audit outcome its refusal gets.
     *
     * @return the status, error code, detail and outcome
     */
    private static Stream<Arguments> memberRefusals() {
        return Stream.of(
                Arguments.of(MembershipStatus.ACTIVE.name(), AuthErrorCode.ALREADY_MEMBER, DETAIL_ALREADY_MEMBER,
                        AuditOutcome.ALREADY_MEMBER),
                Arguments.of(MembershipStatus.DEACTIVATED.name(), AuthErrorCode.MEMBER_DEACTIVATED,
                        DETAIL_MEMBER_DEACTIVATED, AuditOutcome.MEMBER_DEACTIVATED));
    }

    /**
     * Returns requests each missing, or blank in, one field a new account needs, with that field's name.
     *
     * @return the request and the field
     */
    private static Stream<Arguments> missingAccountFields() {
        return Stream.of(
                Arguments.of(new AcceptInviteReq(TOKEN, null, LAST_NAME, null, NEW_PASSWORD), FIELD_FIRST_NAME),
                Arguments.of(new AcceptInviteReq(TOKEN, FIRST_NAME, " ", null, NEW_PASSWORD), FIELD_LAST_NAME),
                Arguments.of(new AcceptInviteReq(TOKEN, FIRST_NAME, LAST_NAME, null, null), FIELD_PASSWORD));
    }

    /**
     * Stubs the token as used for the test's invite, and the invite as pending.
     */
    private void stubUsedAndPending() {
        when(verificationApi.useInvite(new UseInviteCommand(TOKEN))).thenReturn(new UseInviteResult(inviteId));
        stubPending(invite);
    }

    /**
     * Stubs the pending lookup of the test's invite to assert the system scope and return {@code pending}.
     *
     * @param pending the invite, or {@code null} when it is no longer pending
     */
    private void stubPending(@Nullable PendingInvite pending) {
        when(invitationRepo.findPending(inviteId, InvitationStatus.PENDING.name())).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.ofNullable(pending);
        });
    }

    /**
     * Stubs {@code EMAIL}'s account as {@code user}, read in the system scope, with no membership in the business.
     *
     * @param user the account
     */
    private void stubUser(AppUserModel user) {
        when(appUserRepo.findByEmail(EMAIL)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.of(user);
        });
        when(membershipRepo.findStatusByEmail(EMAIL, businessId)).thenReturn(Optional.empty());
    }

    /**
     * Stubs {@code EMAIL}'s membership in the business as {@code status}, read in the system scope.
     *
     * @param status the membership status
     */
    private void stubMembership(String status) {
        when(membershipRepo.findStatusByEmail(EMAIL, businessId)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.of(status);
        });
    }

    /**
     * Stubs a new user's write to throw {@code clash}, after which the email's verified account {@code userId} is
     * found with no membership in the business.
     *
     * @param clash the unique-key clash of the first write
     */
    private void stubNewUserClash(DuplicateKeyException clash) {
        stubUsedAndPending();
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty(), Optional.of(appUser(userId, NOW)));
        when(membershipRepo.findStatusByEmail(EMAIL, businessId)).thenReturn(Optional.empty());
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(inviteRecordService.acceptAsNewUser(invite, ACCOUNT_SETUP)).thenThrow(clash);
    }

    /**
     * Asserts the write runs in the invite's business scope and returns {@code joined}.
     *
     * @param joined the user the write joins
     * @return {@code joined}
     */
    private UUID inBusiness(UUID joined) {
        assertThat(TenantContext.current()).isEqualTo(TenantId.of(businessId));
        return joined;
    }

    /**
     * Asserts accepting {@code request} fails with {@code AUTH_ALREADY_MEMBER}, keeping {@code clash} as the cause.
     *
     * @param request the request
     * @param clash   the expected cause
     */
    private void assertAlreadyMember(AcceptInviteReq request, DuplicateKeyException clash) {
        Throwable thrown = catchThrowable(() -> inviteAcceptService.accept(request, CLIENT_IP));

        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessageContaining(DETAIL_ALREADY_MEMBER)
                .hasCause(clash);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(AuthErrorCode.ALREADY_MEMBER);
    }

    /**
     * Verifies one {@code ACCEPT_INVITE} audit entry with {@code outcome} was written for the caller's IP.
     *
     * @param outcome         the expected outcome
     * @param auditUserId     the expected user, or {@code null}
     * @param auditBusinessId the expected business, or {@code null}
     */
    private void verifyAudit(AuditOutcome outcome, @Nullable UUID auditUserId, @Nullable UUID auditBusinessId) {
        verify(securityAuditService).audit(new AuditEntry(AuditAction.ACCEPT_INVITE, outcome, auditUserId,
                auditBusinessId, CLIENT_IP));
    }
}
