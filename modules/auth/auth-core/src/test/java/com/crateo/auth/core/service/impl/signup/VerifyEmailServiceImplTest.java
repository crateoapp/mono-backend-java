package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.VERIFY_EMAIL_KEY_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.enums.AuditAction;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.enums.RateLimitScope;
import com.crateo.auth.core.model.security.AuditEntry;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.security.SecurityAuditService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.util.Sha256;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.dto.result.VerifyEmailResult;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code VerifyEmailServiceImpl} with every collaborator mocked: the IP limit, the token's key, marking
 * the user verified, and the audit entry of each outcome.
 */
class VerifyEmailServiceImplTest {

    private static final String TOKEN = "verification-token";
    private static final String TOKEN_INVALID = "This link is invalid or has expired";
    private static final String RATE_LIMITED = "Too many requests";
    private static final String UNAVAILABLE = "Verification is unavailable";
    private static final int ONE_ROW = 1;
    private static final int NO_ROWS = 0;
    private static final VerifyEmailCommand COMMAND = new VerifyEmailCommand(
            new IdempotencyKey(String.format(VERIFY_EMAIL_KEY_FORMAT, Sha256.hex(TOKEN))), TOKEN);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);
    private final VerifyEmailServiceImpl verifyEmailService = new VerifyEmailServiceImpl(CLOCK, appUserRepo,
            verificationApi, rateLimitService, securityAuditService);

    private final UUID userId = Ids.newId();

    /**
     * Verifies an accepted token, keyed by its SHA-256, marks the user verified at the clock's time in the system
     * scope, after checking the IP limit, and is audited as {@code SUCCESS}.
     */
    @Test
    void verifiesUserOfAcceptedToken() {
        when(verificationApi.verifyEmail(COMMAND)).thenReturn(new VerifyEmailResult(userId));
        when(appUserRepo.markEmailVerified(userId, NOW)).thenAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return ONE_ROW;
        });

        verifyEmailService.verify(TOKEN, CLIENT_IP);

        verify(rateLimitService).requireIpAllowed(RateLimitScope.EMAIL_VERIFY, CLIENT_IP);
        verify(appUserRepo).markEmailVerified(userId, NOW);
        verifyAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies a second use of the same link, when the email is already verified, still succeeds.
     */
    @Test
    void succeedsWhenAlreadyVerified() {
        when(verificationApi.verifyEmail(COMMAND)).thenReturn(new VerifyEmailResult(userId));
        when(appUserRepo.markEmailVerified(userId, NOW)).thenReturn(NO_ROWS);

        verifyEmailService.verify(TOKEN, CLIENT_IP);

        verifyAudit(AuditOutcome.SUCCESS, userId);
    }

    /**
     * Verifies a refused token is audited as {@code VERIFICATION_TOKEN_INVALID} in the system scope, with no user, and
     * the refusal reaches the caller unchanged.
     */
    @Test
    void auditsAndRethrowsRefusedToken() {
        CrateoException refused = new CrateoException(VerificationErrorCode.TOKEN_INVALID, TOKEN_INVALID);
        when(verificationApi.verifyEmail(COMMAND)).thenThrow(refused);
        doAnswer(call -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return null;
        }).when(securityAuditService).audit(any());

        assertThat(catchThrowable(() -> verifyEmailService.verify(TOKEN, CLIENT_IP))).isSameAs(refused);
        verifyAudit(AuditOutcome.VERIFICATION_TOKEN_INVALID, null);
        verifyNoInteractions(appUserRepo);
    }

    /**
     * Verifies any other failure of VerificationModule reaches the caller unchanged and is not audited.
     */
    @Test
    void rethrowsOtherFailureWithoutAudit() {
        CrateoException unavailable = new CrateoException(CommonErrorCode.VALIDATION_FAILED, UNAVAILABLE);
        when(verificationApi.verifyEmail(COMMAND)).thenThrow(unavailable);

        assertThat(catchThrowable(() -> verifyEmailService.verify(TOKEN, CLIENT_IP))).isSameAs(unavailable);
        verifyNoInteractions(appUserRepo, securityAuditService);
    }

    /**
     * Verifies an IP over its budget is refused before the token is used.
     */
    @Test
    void refusesIpOverBudget() {
        CrateoException limited = new CrateoException(CommonErrorCode.RATE_LIMITED, RATE_LIMITED);
        doThrow(limited).when(rateLimitService).requireIpAllowed(RateLimitScope.EMAIL_VERIFY, CLIENT_IP);

        assertThat(catchThrowable(() -> verifyEmailService.verify(TOKEN, CLIENT_IP))).isSameAs(limited);
        verifyNoInteractions(verificationApi, appUserRepo, securityAuditService);
    }

    /**
     * Verifies one {@code VERIFY_EMAIL} audit entry with {@code outcome} and {@code auditUser}.
     *
     * @param outcome   the expected outcome
     * @param auditUser the expected user, if any
     */
    private void verifyAudit(AuditOutcome outcome, @Nullable UUID auditUser) {
        verify(securityAuditService).audit(new AuditEntry(AuditAction.VERIFY_EMAIL, outcome, auditUser, null,
                CLIENT_IP));
    }
}
