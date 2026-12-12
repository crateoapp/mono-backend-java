package com.crateo.verification.core.adapter;

import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.StartEmailVerificationResult;
import com.crateo.verification.api.dto.result.TokenCheckResult;
import com.crateo.verification.api.dto.result.VerifyEmailResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import com.crateo.verification.core.service.EmailVerificationService;
import com.crateo.verification.core.service.VerificationChallengeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalVerificationApi}: starting hands the command to {@code EmailVerificationService}, which
 * manages its own scope; verifying and checking run in the system scope, since a token belongs to a user rather than
 * a business, and refuse a caller that holds a business's scope.
 */
class LocalVerificationApiTest {

    private final EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);
    private final VerificationChallengeService verificationChallengeService = mock(VerificationChallengeService.class);
    private final LocalVerificationApi localVerificationApi =
            new LocalVerificationApi(emailVerificationService, verificationChallengeService);
    private final VerifyEmailCommand verifyCommand = new VerifyEmailCommand(IdempotencyKey.of(Ids.newId()), TOKEN);
    private final TokenCheckQuery query = new TokenCheckQuery(VerificationPurpose.EMAIL_VERIFICATION, TOKEN);
    private final TenantId business = TenantId.of(Ids.newId());

    /**
     * Verifies no test leaves a scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code startEmailVerification} hands the command to the service outside any scope, so the service
     * can keep the system scope to its own database work, and returns the service's result.
     */
    @Test
    void startHandsOverWithoutAScope() {
        StartEmailVerificationCommand command = startCommand(Ids.newId());
        StartEmailVerificationResult started = new StartEmailVerificationResult(Ids.newId(), NOW.plus(TTL));
        when(emailVerificationService.start(command, EmailTemplate.EMAIL_VERIFICATION)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            return started;
        });

        assertThat(localVerificationApi.startEmailVerification(command)).isSameAs(started);
    }

    /**
     * Verifies {@code startAccountExistsVerification} hands the command to the service with the
     * {@code EMAIL_VERIFICATION_ACCOUNT_EXISTS} template, outside any scope, and returns the service's result.
     */
    @Test
    void startAccountExistsUsesAccountExistsTemplate() {
        StartEmailVerificationCommand command = startCommand(Ids.newId());
        StartEmailVerificationResult started = new StartEmailVerificationResult(Ids.newId(), NOW.plus(TTL));
        when(emailVerificationService.start(command, EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS))
                .thenAnswer(invocation -> {
                    assertThat(TenantContext.isSystem()).isFalse();
                    return started;
                });

        assertThat(localVerificationApi.startAccountExistsVerification(command)).isSameAs(started);
    }

    /**
     * Verifies {@code verifyEmail} uses the token in the system scope and returns the service's result.
     */
    @Test
    void verifiesInTheSystemScope() {
        VerifyEmailResult verified = new VerifyEmailResult(Ids.newId());
        when(verificationChallengeService.verifyEmail(verifyCommand)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return verified;
        });

        assertThat(localVerificationApi.verifyEmail(verifyCommand)).isSameAs(verified);
    }

    /**
     * Verifies {@code checkToken} checks the token in the system scope and returns the service's result.
     */
    @Test
    void checksInTheSystemScope() {
        TokenCheckResult checked = TokenCheckResult.accepted(NOW.plus(TTL));
        when(verificationChallengeService.check(query)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return checked;
        });

        assertThat(localVerificationApi.checkToken(query)).isSameAs(checked);
    }

    /**
     * Verifies a caller already in the system scope, e.g. a job, is joined rather than refused.
     */
    @Test
    void joinsTheSystemScope() {
        TokenCheckResult checked = TokenCheckResult.refused();
        when(verificationChallengeService.check(query)).thenReturn(checked);

        assertThat(TenantContext.callAsSystem(() -> localVerificationApi.checkToken(query))).isSameAs(checked);
    }

    /**
     * Verifies a caller holding a business's scope is refused before the service verifies or checks anything.
     */
    @Test
    void refusesATenantScope() {
        assertThatThrownBy(() -> TenantContext.runAs(business, () -> localVerificationApi.verifyEmail(verifyCommand)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAs(business, () -> localVerificationApi.checkToken(query)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(verificationChallengeService);
    }
}
