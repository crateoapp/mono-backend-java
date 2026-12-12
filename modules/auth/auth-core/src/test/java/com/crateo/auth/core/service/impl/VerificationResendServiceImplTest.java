package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.constant.SignUpConstants.OPEN_STATUSES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.AccountExistsEmailSender;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.AppUserModel;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.ResendSlot;
import com.crateo.auth.core.model.SignInResult.EmailVerificationRequired;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.tenant.TenantContext;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code VerificationResendServiceImpl} with every collaborator mocked: when a new link goes out (a
 * free slot, an unverified user, no open sign-up) and which one, when a verified user gets the {@code ACCOUNT_EXISTS}
 * email, what each outcome answers and audits, and that the resend form answers alike for every address.
 */
class VerificationResendServiceImplTest {

    private static final String PADDED_EMAIL = String.format("  %s  ", EMAIL.toUpperCase());
    private static final String NOT_AN_EMAIL = "not-an-email";
    private static final String RATE_LIMITED = "Too many requests";
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final Duration COOLDOWN_LEFT = Duration.ofSeconds(42);
    private static final ResendSlot FREE = new ResendSlot(true, COOLDOWN);
    private static final ResendSlot BUSY = new ResendSlot(false, COOLDOWN_LEFT);

    private final SignUpRepo signUpRepo = mock(SignUpRepo.class);
    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final VerificationEmailSender verificationEmailSender = mock(VerificationEmailSender.class);
    private final AccountExistsEmailSender accountExistsEmailSender = mock(AccountExistsEmailSender.class);
    private final VerificationResendServiceImpl verificationResendService = new VerificationResendServiceImpl(CLOCK,
            signUpRepo, appUserRepo, rateLimitService, securityAuditService, verificationEmailSender,
            accountExistsEmailSender);

    private final UUID userId = Ids.newId();
    private final AppUserModel unverified = new AppUserModel(userId, PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, null);
    private final AppUserModel verified = new AppUserModel(userId, PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, NOW);

    /**
     * Verifies a sign-in with a free slot and a finished sign-up sends a new link, in the system scope, answers sent
     * with the next slot a full cooldown away, and is audited as {@code SUCCESS}.
     */
    @Test
    void afterSignInSendsLinkWhenSlotFree() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return false;
        });

        EmailVerificationRequired result = verificationResendService.resendAfterSignIn(unverified, EMAIL, CLIENT_IP);

        assertThat(result).isEqualTo(new EmailVerificationRequired(true, NOW.plus(COOLDOWN)));
        verify(verificationEmailSender).send(userId, EMAIL, FIRST_NAME);
        verifyAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies a sign-in within the cooldown, once the sign-up is finished, sends nothing, answers not sent with what
     * is left of the cooldown, and is audited as {@code RESEND_COOLDOWN}.
     */
    @Test
    void afterSignInSendsNothingDuringCooldown() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(BUSY);
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenReturn(false);

        EmailVerificationRequired result = verificationResendService.resendAfterSignIn(unverified, EMAIL, CLIENT_IP);

        assertThat(result).isEqualTo(new EmailVerificationRequired(false, NOW.plus(COOLDOWN_LEFT)));
        verifyNoInteractions(verificationEmailSender);
        verifyAudit(AuditOutcome.RESEND_COOLDOWN, userId);
    }

    /**
     * Verifies a sign-in within the cooldown while the sign-up is still open answers sent, since the saga sends the
     * first link whatever the slot says, sends nothing itself, and is audited as {@code RESEND_NOT_NEEDED}.
     */
    @Test
    void afterSignInDuringCooldownAnswersSentWhileSignUpOpen() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(BUSY);
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenReturn(true);

        EmailVerificationRequired result = verificationResendService.resendAfterSignIn(unverified, EMAIL, CLIENT_IP);

        assertThat(result).isEqualTo(new EmailVerificationRequired(true, NOW.plus(COOLDOWN_LEFT)));
        verifyNoInteractions(verificationEmailSender);
        verifyAudit(AuditOutcome.RESEND_NOT_NEEDED, userId);
    }

    /**
     * Verifies a sign-in while the sign-up is still open sends nothing, since the saga sends the first link, yet
     * answers sent, and is audited as {@code RESEND_NOT_NEEDED}.
     */
    @Test
    void afterSignInLeavesFirstLinkToOpenSignUp() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenReturn(true);

        EmailVerificationRequired result = verificationResendService.resendAfterSignIn(unverified, EMAIL, CLIENT_IP);

        assertThat(result).isEqualTo(new EmailVerificationRequired(true, NOW.plus(COOLDOWN)));
        verifyNoInteractions(verificationEmailSender);
        verifyAudit(AuditOutcome.RESEND_NOT_NEEDED, userId);
    }

    /**
     * Verifies the resend form normalises the email, checks the IP limit first, sends to an unverified user, and
     * answers when the next link may be asked for.
     */
    @Test
    void resendSendsLinkToUnverifiedUser() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(unverified));

        assertThat(verificationResendService.resend(PADDED_EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN));
        verify(rateLimitService).requireIpAllowed(RateLimitScope.EMAIL_RESEND, CLIENT_IP);
        verify(verificationEmailSender).send(userId, EMAIL, FIRST_NAME);
        verifyAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies the resend form within the cooldown sends nothing and answers what is left of it.
     */
    @Test
    void resendSendsNothingDuringCooldown() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(BUSY);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(unverified));

        assertThat(verificationResendService.resend(EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN_LEFT));
        verifyNoInteractions(verificationEmailSender);
        verifyAudit(AuditOutcome.RESEND_COOLDOWN, userId);
    }

    /**
     * Verifies an email with no account sends nothing, takes the slot as any other address does, answers the same
     * shape, and is audited as {@code RESEND_NOT_NEEDED} with no user.
     */
    @Test
    void resendSendsNothingToUnknownEmail() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThat(verificationResendService.resend(EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN));
        verifyNoInteractions(verificationEmailSender, accountExistsEmailSender);
        verifyAudit(AuditOutcome.RESEND_NOT_NEEDED, null);
    }

    /**
     * Verifies the resend form for a verified email sends its owner the {@code ACCOUNT_EXISTS} email in the system
     * scope, no link, answers the same shape as any address, and is audited as {@code ACCOUNT_EXISTS_SENT}.
     */
    @Test
    void resendSendsAccountExistsToVerifiedEmail() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.of(verified);
        });

        assertThat(verificationResendService.resend(EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN));
        verify(accountExistsEmailSender).send(userId, EMAIL, FIRST_NAME);
        verifyNoInteractions(verificationEmailSender, signUpRepo);
        verifyAudit(AuditOutcome.ACCOUNT_EXISTS_SENT, userId);
    }

    /**
     * Verifies a verified email within the cooldown is sent nothing, answers what is left of the cooldown, and is
     * audited as {@code RESEND_COOLDOWN}.
     */
    @Test
    void resendSendsVerifiedEmailNothingDuringCooldown() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(BUSY);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(verified));

        assertThat(verificationResendService.resend(EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN_LEFT));
        verifyNoInteractions(verificationEmailSender, accountExistsEmailSender);
        verifyAudit(AuditOutcome.RESEND_COOLDOWN, userId);
    }

    /**
     * Verifies a sign-up with the email of an unverified account sends a new link whose email says the account
     * exists, not the plain one, without checking an IP budget, and is audited as {@code SUCCESS}.
     */
    @Test
    void afterSignUpSendsAccountExistsLinkToUnverifiedUser() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(unverified));
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenReturn(false);

        verificationResendService.sendAfterSignUp(EMAIL, CLIENT_IP);

        verify(verificationEmailSender).sendAccountExists(userId, EMAIL, FIRST_NAME);
        verify(verificationEmailSender, never()).send(any(), anyString(), anyString());
        verify(rateLimitService, never()).requireIpAllowed(any(), anyString());
        verifyNoInteractions(accountExistsEmailSender);
        verifyAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies a sign-up with the email of a verified account sends its owner the {@code ACCOUNT_EXISTS} email.
     */
    @Test
    void afterSignUpSendsAccountExistsToVerifiedUser() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(verified));

        verificationResendService.sendAfterSignUp(EMAIL, CLIENT_IP);

        verify(accountExistsEmailSender).send(userId, EMAIL, FIRST_NAME);
        verifyNoInteractions(verificationEmailSender);
        verifyAudit(AuditOutcome.ACCOUNT_EXISTS_SENT, userId);
    }

    /**
     * Verifies a sign-up with the email of an account whose own sign-up is still open sends nothing, since its saga
     * sends the first link, and is audited as {@code RESEND_NOT_NEEDED}.
     */
    @Test
    void afterSignUpLeavesFirstLinkToOpenSignUp() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(unverified));
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenReturn(true);

        verificationResendService.sendAfterSignUp(EMAIL, CLIENT_IP);

        verifyNoInteractions(verificationEmailSender, accountExistsEmailSender);
        verifyAudit(AuditOutcome.RESEND_NOT_NEEDED, userId);
    }

    /**
     * Verifies a sign-up with the email of an unverified account within the cooldown sends nothing and is audited as
     * {@code RESEND_COOLDOWN}.
     */
    @Test
    void afterSignUpSendsNothingDuringCooldown() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(BUSY);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(unverified));
        when(signUpRepo.existsOpenByUserId(userId, OPEN_STATUSES)).thenReturn(false);

        verificationResendService.sendAfterSignUp(EMAIL, CLIENT_IP);

        verifyNoInteractions(verificationEmailSender, accountExistsEmailSender);
        verifyAudit(AuditOutcome.RESEND_COOLDOWN, userId);
    }

    /**
     * Verifies a sign-up whose account is gone by the time of the lookup sends nothing and is audited as
     * {@code RESEND_NOT_NEEDED} with no user.
     */
    @Test
    void afterSignUpSendsNothingWhenAccountGone() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());

        verificationResendService.sendAfterSignUp(EMAIL, CLIENT_IP);

        verifyNoInteractions(verificationEmailSender, accountExistsEmailSender);
        verifyAudit(AuditOutcome.RESEND_NOT_NEEDED, null);
    }

    /**
     * Verifies the resend form takes the slot before looking up the user, so every address costs the same work.
     */
    @Test
    void resendTakesSlotBeforeLookup() {
        doAnswer(call -> {
            verifyNoInteractions(appUserRepo);
            return FREE;
        }).when(rateLimitService).reserveResend(EMAIL);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());

        verificationResendService.resend(EMAIL, CLIENT_IP);

        verify(appUserRepo).findByEmail(EMAIL);
    }

    /**
     * Verifies an IP over its budget is refused before the email is read or a slot taken.
     */
    @Test
    void resendRefusesIpOverBudget() {
        CrateoException limited = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        doThrow(limited).when(rateLimitService).requireIpAllowed(RateLimitScope.EMAIL_RESEND, CLIENT_IP);

        assertThat(catchThrowable(() -> verificationResendService.resend(EMAIL, CLIENT_IP))).isSameAs(limited);
        verify(rateLimitService, never()).reserveResend(anyString());
        verifyNoInteractions(appUserRepo, verificationEmailSender, securityAuditService);
    }

    /**
     * Verifies a malformed email is refused before a slot is taken.
     */
    @Test
    void resendRefusesMalformedEmail() {
        Throwable thrown = catchThrowable(() -> verificationResendService.resend(NOT_AN_EMAIL, CLIENT_IP));

        assertThat(thrown).isInstanceOf(CrateoException.class);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
        verify(rateLimitService, never()).reserveResend(anyString());
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies one {@code RESEND_VERIFICATION} audit entry with {@code outcome} and {@code auditUser}.
     *
     * @param outcome   the expected outcome
     * @param auditUser the expected user, if any
     */
    private void verifyAudit(AuditOutcome outcome, @Nullable UUID auditUser) {
        verify(securityAuditService).audit(new AuditEntry(AuditAction.RESEND_VERIFICATION, outcome, auditUser, null,
                CLIENT_IP));
    }
}
