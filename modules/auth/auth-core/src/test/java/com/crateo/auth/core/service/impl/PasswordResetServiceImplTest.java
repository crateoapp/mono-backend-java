package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.appUser;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.constant.PasswordConstants.DETAIL_SIGN_IN_BUSY;
import static com.crateo.auth.core.constant.PasswordResetConstants.AUTH_VERSION_WRITE_TIMEOUT_MILLIS;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.security.SecurityConstants.AUTH_VERSION_KEY_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.api.AuthErrorCode;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.AppUserModel;
import com.crateo.auth.core.model.AuditEntry;
import com.crateo.auth.core.model.PasswordChange;
import com.crateo.auth.core.model.ResendSlot;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.PasswordEncoderService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.SecurityAuditService;
import com.crateo.auth.core.service.UserCredentialService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.cache.CachingTemplateService;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.UsePasswordResetCommand;
import com.crateo.verification.api.dto.result.UsePasswordResetResult;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.InOrder;

/**
 * Unit tests for {@code PasswordResetServiceImpl} with every collaborator mocked: when a reset link goes out and what
 * each request answers and audits; and for a confirmation, the order of hashing, using the token and changing the
 * password, the steps after the commit, and each failure.
 */
class PasswordResetServiceImplTest {

    private static final String TOKEN = "reset-token";
    private static final String PADDED_EMAIL = String.format("  %s  ", EMAIL.toUpperCase());
    private static final String NOT_AN_EMAIL = "not-an-email";
    private static final String RATE_LIMITED = "Too many requests";
    private static final String TOKEN_INVALID = "This link is invalid or has expired";
    private static final String UNAVAILABLE = "Verification is unavailable";
    private static final long NEW_AUTH_VERSION = AUTH_VERSION + 1;
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final Duration COOLDOWN_LEFT = Duration.ofSeconds(42);
    private static final Duration WRITE_TIMEOUT = Duration.ofMillis(AUTH_VERSION_WRITE_TIMEOUT_MILLIS);
    private static final ResendSlot FREE = new ResendSlot(true, COOLDOWN);
    private static final ResendSlot BUSY = new ResendSlot(false, COOLDOWN_LEFT);
    private static final UsePasswordResetCommand USE_COMMAND = new UsePasswordResetCommand(TOKEN);
    private static final PasswordChange CHANGE = new PasswordChange(EMAIL, NEW_AUTH_VERSION);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final UserCredentialService userCredentialService = mock(UserCredentialService.class);
    /** Real {@code getKey}, so the key under test is the one {@code AuthVersionCheck} reads. */
    private final CachingTemplateService cachingTemplateService =
            mock(CachingTemplateService.class, Answers.CALLS_REAL_METHODS);
    private final PasswordEncoderService passwordEncoderService = mock(PasswordEncoderService.class);
    private final VerificationEmailSender verificationEmailSender = mock(VerificationEmailSender.class);
    private final PasswordResetServiceImpl passwordResetService = new PasswordResetServiceImpl(CLOCK, appUserRepo,
            properties(), verificationApi, rateLimitService, securityAuditService, userCredentialService,
            cachingTemplateService, passwordEncoderService, verificationEmailSender);

    private final UUID userId = Ids.newId();
    private final String authVersionKey = String.format(CACHE_KEY_FORMAT, CACHE_KEY_PREFIX,
            String.format(AUTH_VERSION_KEY_FORMAT, userId));
    private final AppUserModel user = appUser(userId, null);

    /**
     * Verifies a request with a free slot, after the IP check, emails the normalised address's owner a link from the
     * system scope, answers a full cooldown away, and is audited as {@code SUCCESS}.
     */
    @Test
    void requestSendsLinkWhenSlotFree() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return Optional.of(user);
        });

        assertThat(passwordResetService.requestReset(PADDED_EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN));

        verify(rateLimitService).requireIpAllowed(RateLimitScope.PASSWORD_RESET, CLIENT_IP);
        verify(verificationEmailSender).sendPasswordReset(userId, EMAIL, FIRST_NAME);
        verifyRequestAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies a request within the cooldown sends nothing, answers what is left of it, and is audited as
     * {@code RESEND_COOLDOWN}.
     */
    @Test
    void requestSendsNothingDuringCooldown() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(BUSY);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        assertThat(passwordResetService.requestReset(EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN_LEFT));

        verifyNoInteractions(verificationEmailSender);
        verifyRequestAudit(AuditOutcome.RESEND_COOLDOWN, userId);
    }

    /**
     * Verifies a request for an email with no account sends nothing, answers like any other address, and is audited
     * as {@code NO_ACCOUNT} with no user.
     */
    @Test
    void requestForUnknownEmailAnswersAlike() {
        when(rateLimitService.reserveResend(EMAIL)).thenReturn(FREE);
        when(appUserRepo.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThat(passwordResetService.requestReset(EMAIL, CLIENT_IP)).isEqualTo(NOW.plus(COOLDOWN));

        verifyNoInteractions(verificationEmailSender);
        verifyRequestAudit(AuditOutcome.NO_ACCOUNT, null);
    }

    /**
     * Verifies a request from an IP over its budget, or with a malformed email, is refused before the cooldown slot
     * is taken.
     */
    @Test
    void requestRefusedBeforeSlot() {
        CrateoException limited = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        doThrow(limited).doNothing()
                .when(rateLimitService).requireIpAllowed(RateLimitScope.PASSWORD_RESET, CLIENT_IP);

        assertThat(catchThrowable(() -> passwordResetService.requestReset(EMAIL, CLIENT_IP))).isSameAs(limited);
        Throwable malformed = catchThrowable(() -> passwordResetService.requestReset(NOT_AN_EMAIL, CLIENT_IP));
        assertThat(((CrateoException) malformed).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
        verify(rateLimitService, never()).reserveResend(anyString());
        verifyNoInteractions(appUserRepo, verificationEmailSender, securityAuditService);
    }

    /**
     * Verifies a confirmation hashes the password before using the token, changes it in the system scope, then has
     * Redis raise the user's authorization version for one access-token lifetime, forgets the email's sign-in
     * failures, and is audited as {@code SUCCESS}.
     */
    @Test
    void confirmChangesPasswordThenRevokesTokens() {
        stubAcceptedToken();
        when(cachingTemplateService.setIfGreater(NEW_AUTH_VERSION, authVersionKey, ACCESS_TTL, WRITE_TIMEOUT))
                .thenReturn(true);

        passwordResetService.confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD);

        InOrder order = inOrder(rateLimitService, passwordEncoderService, verificationApi, userCredentialService,
                cachingTemplateService, securityAuditService);
        order.verify(rateLimitService).requireIpAllowed(RateLimitScope.PASSWORD_RESET_CONFIRM, CLIENT_IP);
        order.verify(passwordEncoderService).hash(NEW_PASSWORD);
        order.verify(verificationApi).usePasswordReset(USE_COMMAND);
        order.verify(userCredentialService).changePassword(userId, PASSWORD_HASH);
        order.verify(cachingTemplateService).setIfGreater(NEW_AUTH_VERSION, authVersionKey, ACCESS_TTL, WRITE_TIMEOUT);
        order.verify(rateLimitService).clearFailures(EMAIL);
        order.verify(securityAuditService)
                .audit(new AuditEntry(AuditAction.RESET_PASSWORD, AuditOutcome.SUCCESS, userId, null, CLIENT_IP));
    }

    /**
     * Verifies a failed Redis write is not thrown: the password is already changed, so the failures are still
     * forgotten and the reset audited as {@code SUCCESS}.
     */
    @Test
    void confirmSucceedsWhenRedisWriteFails() {
        stubAcceptedToken();
        when(cachingTemplateService.setIfGreater(NEW_AUTH_VERSION, authVersionKey, ACCESS_TTL, WRITE_TIMEOUT))
                .thenReturn(false);

        passwordResetService.confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD);

        verify(rateLimitService).clearFailures(EMAIL);
        verifyResetAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies a refused token is audited as {@code VERIFICATION_TOKEN_INVALID} in the system scope, with no user,
     * reaches the caller unchanged, and changes nothing.
     */
    @Test
    void confirmAuditsAndRethrowsRefusedToken() {
        CrateoException refused = new CrateoException(VerificationErrorCode.TOKEN_INVALID, TOKEN_INVALID);
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(verificationApi.usePasswordReset(USE_COMMAND)).thenThrow(refused);
        doAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return null;
        }).when(securityAuditService).audit(any());

        assertThat(catchThrowable(() -> passwordResetService.confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD)))
                .isSameAs(refused);
        verifyResetAudit(AuditOutcome.VERIFICATION_TOKEN_INVALID, null);
        verifyNoInteractions(userCredentialService, cachingTemplateService);
    }

    /**
     * Verifies any other failure of VerificationModule reaches the caller unchanged, unaudited, and changes nothing.
     */
    @Test
    void confirmRethrowsOtherFailureWithoutAudit() {
        CrateoException unavailable = new CrateoException(CommonErrorCode.VALIDATION_FAILED, UNAVAILABLE);
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(verificationApi.usePasswordReset(USE_COMMAND)).thenThrow(unavailable);

        assertThat(catchThrowable(() -> passwordResetService.confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD)))
                .isSameAs(unavailable);
        verifyNoInteractions(userCredentialService, cachingTemplateService, securityAuditService);
    }

    /**
     * Verifies an IP over its budget is refused before hashing, and a busy hasher before the token is used, so the
     * link is never spent.
     */
    @Test
    void confirmRefusedBeforeTokenIsUsed() {
        CrateoException limited = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        CrateoException busy = new CrateoException(AuthErrorCode.SIGN_IN_BUSY, DETAIL_SIGN_IN_BUSY);
        doThrow(limited).doNothing()
                .when(rateLimitService).requireIpAllowed(RateLimitScope.PASSWORD_RESET_CONFIRM, CLIENT_IP);
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenThrow(busy);

        assertThat(catchThrowable(() -> passwordResetService.confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD)))
                .isSameAs(limited);
        assertThat(catchThrowable(() -> passwordResetService.confirmReset(CLIENT_IP, TOKEN, NEW_PASSWORD)))
                .isSameAs(busy);
        verify(passwordEncoderService).hash(NEW_PASSWORD);
        verifyNoInteractions(verificationApi, userCredentialService, securityAuditService);
    }

    /**
     * Stubs a hashed password, an accepted token, and a password change made in the system scope.
     */
    private void stubAcceptedToken() {
        when(passwordEncoderService.hash(NEW_PASSWORD)).thenReturn(PASSWORD_HASH);
        when(verificationApi.usePasswordReset(USE_COMMAND)).thenReturn(new UsePasswordResetResult(userId));
        when(userCredentialService.changePassword(userId, PASSWORD_HASH)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return CHANGE;
        });
    }

    /**
     * Verifies one async {@code REQUEST_PASSWORD_RESET} audit entry with {@code outcome} and {@code auditUser}.
     *
     * @param outcome   the expected outcome
     * @param auditUser the expected user, if any
     */
    private void verifyRequestAudit(AuditOutcome outcome, @Nullable UUID auditUser) {
        verify(securityAuditService).audit(new AuditEntry(AuditAction.REQUEST_PASSWORD_RESET, outcome, auditUser,
                null, CLIENT_IP, true));
    }

    /**
     * Verifies one sync {@code RESET_PASSWORD} audit entry with {@code outcome} and {@code auditUser}.
     *
     * @param outcome   the expected outcome
     * @param auditUser the expected user, if any
     */
    private void verifyResetAudit(AuditOutcome outcome, @Nullable UUID auditUser) {
        verify(securityAuditService).audit(new AuditEntry(AuditAction.RESET_PASSWORD, outcome, auditUser, null,
                CLIENT_IP));
    }
}
