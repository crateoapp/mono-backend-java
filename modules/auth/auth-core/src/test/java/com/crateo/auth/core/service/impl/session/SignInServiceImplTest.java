package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.SELECTION_TTL;
import static com.crateo.auth.core.AuthTestFixtures.appUser;
import static com.crateo.auth.core.AuthTestFixtures.assertCrateoFailure;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.password.PasswordConstants.DETAIL_SIGN_IN_BUSY;
import static com.crateo.auth.core.constant.session.SignInConstants.DETAIL_INVALID_BUSINESS_SELECTION;
import static com.crateo.auth.core.constant.session.SignInConstants.DETAIL_INVALID_CREDENTIALS;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.IssuedTokens;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.SignInResult.EmailVerificationRequired;
import com.crateo.auth.core.model.session.SignInResult.SelectionRequired;
import com.crateo.auth.core.model.session.SignInResult.SignedIn;
import com.crateo.auth.core.model.session.SignInResult;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.auth.core.service.session.SelectionTokenService;
import com.crateo.auth.core.service.session.SessionService;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code SignInServiceImpl} with every collaborator mocked: each sign-in outcome and its audit entry,
 * the attempt bookkeeping, and the business selection.
 */
class SignInServiceImplTest {

    private static final String NORMALIZED_EMAIL = Emails.normalize(EMAIL);
    private static final String SELECTION_TOKEN = "selection-token";
    private static final String ACCESS_TOKEN = "access-token";
    private static final String REFRESH_TOKEN = "refresh-token";
    private static final String RATE_LIMITED = "Too many requests";
    private static final Map<String, Role> OWNER_ACL = Map.of(ALL_LOCATIONS, Role.OWNER);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final PasswordEncoderService passwordEncoderService = mock(PasswordEncoderService.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SessionService sessionService = mock(SessionService.class);
    private final SelectionTokenService selectionTokenService = mock(SelectionTokenService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final VerificationResendService verificationResendService = mock(VerificationResendService.class);
    private final SignInServiceImpl signInService = new SignInServiceImpl(appUserRepo, sessionService,
            rateLimitService, membershipService, securityAuditService, selectionTokenService, passwordEncoderService,
            verificationResendService);

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final TenantId tenantId = TenantId.of(businessId);
    private final AppUserModel user = appUser(userId, NOW);
    private final IssuedTokens tokens = new IssuedTokens(tenantId, new IssuedToken(ACCESS_TOKEN, NOW.plus(ACCESS_TTL)),
            new IssuedToken(REFRESH_TOKEN, NOW.plus(REFRESH_TTL)));

    /**
     * Verifies a client IP over its budget is refused before anything else runs.
     */
    @Test
    void signInRefusesIpOverBudget() {
        CrateoException limited = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        doThrow(limited).when(rateLimitService).requireIpAllowed(RateLimitScope.SIGN_IN, CLIENT_IP);

        assertThat(catchThrowable(() -> signInService.signIn(EMAIL, PASSWORD, CLIENT_IP))).isSameAs(limited);
        verifyNoInteractions(appUserRepo, passwordEncoderService, securityAuditService);
    }

    /**
     * Verifies a locked email is refused before its password is checked, and audited as {@code LOCKED_OUT}.
     */
    @Test
    void signInRefusesLockedEmail() {
        CrateoException locked = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        doThrow(locked).when(rateLimitService).reserveAttempt(NORMALIZED_EMAIL);

        assertThat(catchThrowable(() -> signInService.signIn(EMAIL, PASSWORD, CLIENT_IP))).isSameAs(locked);
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.LOCKED_OUT, null, null);
        verifyNoInteractions(appUserRepo, passwordEncoderService);
    }

    /**
     * Verifies an unknown email still runs the dummy check, keeps the attempt taken, and is refused as invalid
     * credentials with no user in the audit entry.
     */
    @Test
    void signInRefusesUnknownEmail() {
        when(appUserRepo.findByEmail(NORMALIZED_EMAIL)).thenReturn(Optional.empty());

        assertInvalidCredentials();
        verify(passwordEncoderService).matchDummy(PASSWORD);
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.INVALID_CREDENTIALS, null, null);
        verify(rateLimitService, never()).refundAttempt(anyString());
        verify(rateLimitService, never()).clearFailures(anyString());
    }

    /**
     * Verifies a wrong password keeps the attempt taken and is audited with the user.
     */
    @Test
    void signInRefusesWrongPassword() {
        knownUser(false);

        assertInvalidCredentials();
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.INVALID_CREDENTIALS, userId, null);
        verify(rateLimitService, never()).refundAttempt(anyString());
        verify(rateLimitService, never()).clearFailures(anyString());
    }

    /**
     * Verifies a check refused for lack of a hashing slot gives the attempt back, since the password was never
     * checked.
     */
    @Test
    void signInBusyRefundsAttempt() {
        when(appUserRepo.findByEmail(NORMALIZED_EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoderService.matches(PASSWORD, PASSWORD_HASH))
                .thenThrow(new CrateoException(AuthErrorCode.SIGN_IN_BUSY, DETAIL_SIGN_IN_BUSY));

        assertCrateoFailure(() -> signInService.signIn(EMAIL, PASSWORD, CLIENT_IP), AuthErrorCode.SIGN_IN_BUSY,
                DETAIL_SIGN_IN_BUSY);
        verify(rateLimitService).refundAttempt(NORMALIZED_EMAIL);
    }

    /**
     * Verifies a user with no active business is refused as invalid credentials, after the email's failures are
     * cleared, and audited as {@code NO_ACTIVE_MEMBERSHIP}.
     */
    @Test
    void signInRefusesUserWithoutBusiness() {
        knownUser(true);
        when(membershipService.activeAccess(userId)).thenReturn(Map.of());

        assertInvalidCredentials();
        verify(rateLimitService).clearFailures(NORMALIZED_EMAIL);
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.NO_ACTIVE_MEMBERSHIP, userId, null);
        verifyNoInteractions(sessionService);
    }

    /**
     * Verifies a user with several businesses gets a selection token and the business IDs in ID order.
     */
    @Test
    void signInWithSeveralBusinessesRequiresSelection() {
        knownUser(true);
        UUID laterBusinessId = Ids.newId();
        when(membershipService.activeAccess(userId))
                .thenReturn(Map.of(laterBusinessId, OWNER_ACL, businessId, OWNER_ACL));
        IssuedToken selection = new IssuedToken(SELECTION_TOKEN, NOW.plus(SELECTION_TTL));
        when(selectionTokenService.issue(userId)).thenReturn(selection);

        SignInResult result = signInService.signIn(EMAIL, PASSWORD, CLIENT_IP);

        assertThat(result).isEqualTo(new SelectionRequired(selection, List.of(businessId, laterBusinessId)));
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.BUSINESS_SELECTION_REQUIRED, userId, null);
        verifyNoInteractions(sessionService);
    }

    /**
     * Verifies a user with one business is signed in to it, with the user's authorization version, and audited.
     */
    @Test
    void signInWithOneBusinessStartsSession() {
        knownUser(true);
        when(membershipService.activeAccess(userId)).thenReturn(Map.of(businessId, OWNER_ACL));
        when(sessionService.start(new SessionAccess(userId, tenantId, OWNER_ACL, AUTH_VERSION, identity())))
                .thenReturn(tokens);

        SignInResult result = signInService.signIn(EMAIL, PASSWORD, CLIENT_IP);

        assertThat(result).isEqualTo(new SignedIn(tokens));
        verify(rateLimitService).clearFailures(NORMALIZED_EMAIL);
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Verifies a user whose email is unverified gets no session, even with a business: the email's failures are
     * cleared, the sign-in is audited as {@code EMAIL_UNVERIFIED}, and the answer is what the resend service gives,
     * asked in the system scope.
     */
    @Test
    void signInOfUnverifiedUserRequiresVerification() {
        AppUserModel unverified = appUser(userId, null);
        when(appUserRepo.findByEmail(NORMALIZED_EMAIL)).thenReturn(Optional.of(unverified));
        when(passwordEncoderService.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);
        EmailVerificationRequired pending = new EmailVerificationRequired(true, NOW.plus(RESEND_COOLDOWN));
        when(verificationResendService.resendAfterSignIn(unverified, NORMALIZED_EMAIL, CLIENT_IP)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return pending;
        });

        SignInResult result = signInService.signIn(EMAIL, PASSWORD, CLIENT_IP);

        assertThat(result).isSameAs(pending);
        verify(rateLimitService).clearFailures(NORMALIZED_EMAIL);
        verifyAudit(AuditAction.SIGN_IN, AuditOutcome.EMAIL_UNVERIFIED, userId, null);
        verifyNoInteractions(membershipService, sessionService, selectionTokenService);
    }

    /**
     * Verifies a wrong password of an unverified user is refused as for anyone, without sending a verification link.
     */
    @Test
    void wrongPasswordOfUnverifiedUserSendsNoLink() {
        AppUserModel unverified = appUser(userId, null);
        when(appUserRepo.findByEmail(NORMALIZED_EMAIL)).thenReturn(Optional.of(unverified));
        when(passwordEncoderService.matches(PASSWORD, PASSWORD_HASH)).thenReturn(false);

        assertInvalidCredentials();
        verifyNoInteractions(verificationResendService);
    }

    /**
     * Verifies an invalid or expired selection token is refused and audited without a user.
     */
    @Test
    void selectBusinessRefusesInvalidToken() {
        when(selectionTokenService.verify(SELECTION_TOKEN)).thenReturn(Optional.empty());

        assertInvalidSelection();
        verifyAudit(AuditAction.SELECT_BUSINESS, AuditOutcome.INVALID_SELECTION, null, businessId);
        verifyNoInteractions(membershipService, sessionService);
    }

    /**
     * Verifies a business the user has no active membership in is refused and audited with the user.
     */
    @Test
    void selectBusinessRefusesBusinessWithoutMembership() {
        when(selectionTokenService.verify(SELECTION_TOKEN)).thenReturn(Optional.of(userId));
        when(membershipService.sessionAccess(userId, tenantId)).thenReturn(Optional.empty());

        assertInvalidSelection();
        verifyAudit(AuditAction.SELECT_BUSINESS, AuditOutcome.INVALID_SELECTION, userId, businessId);
        verifyNoInteractions(sessionService);
    }

    /**
     * Verifies a valid selection starts the session in the chosen business and is audited.
     */
    @Test
    void selectBusinessStartsSession() {
        SessionAccess access = new SessionAccess(userId, tenantId, OWNER_ACL, AUTH_VERSION, identity());
        when(selectionTokenService.verify(SELECTION_TOKEN)).thenReturn(Optional.of(userId));
        when(membershipService.sessionAccess(userId, tenantId)).thenReturn(Optional.of(access));
        when(sessionService.start(access)).thenReturn(tokens);

        assertThat(signInService.selectBusiness(SELECTION_TOKEN, tenantId, CLIENT_IP)).isSameAs(tokens);
        verify(rateLimitService).requireIpAllowed(RateLimitScope.SIGN_IN, CLIENT_IP);
        verifyAudit(AuditAction.SELECT_BUSINESS, AuditOutcome.SUCCESS, userId, businessId);
    }

    /**
     * Stubs the user found by email and whether {@code PASSWORD} is theirs.
     *
     * @param passwordMatches the password check's answer
     */
    private void knownUser(boolean passwordMatches) {
        when(appUserRepo.findByEmail(NORMALIZED_EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoderService.matches(PASSWORD, PASSWORD_HASH)).thenReturn(passwordMatches);
    }

    /**
     * Asserts sign-in fails with {@code AUTH_INVALID_CREDENTIALS} and starts no session.
     */
    private void assertInvalidCredentials() {
        assertCrateoFailure(() -> signInService.signIn(EMAIL, PASSWORD, CLIENT_IP), AuthErrorCode.INVALID_CREDENTIALS,
                DETAIL_INVALID_CREDENTIALS);
        verify(sessionService, never()).start(any());
    }

    /**
     * Asserts the business selection fails with {@code AUTH_INVALID_BUSINESS_SELECTION}.
     */
    private void assertInvalidSelection() {
        assertCrateoFailure(() -> signInService.selectBusiness(SELECTION_TOKEN, tenantId, CLIENT_IP),
                AuthErrorCode.INVALID_BUSINESS_SELECTION, DETAIL_INVALID_BUSINESS_SELECTION);
    }

    /**
     * Verifies exactly this async audit entry was written.
     *
     * @param action     the action
     * @param outcome    the outcome
     * @param auditUser  the user, if any
     * @param business   the business, if any
     */
    private void verifyAudit(AuditAction action, AuditOutcome outcome, UUID auditUser, UUID business) {
        verify(securityAuditService).audit(new AuditEntry(action, outcome, auditUser, business, CLIENT_IP, true));
    }
}
