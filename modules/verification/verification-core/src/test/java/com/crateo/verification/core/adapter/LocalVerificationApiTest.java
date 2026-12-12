package com.crateo.verification.core.adapter;

import static com.crateo.verification.core.VerificationTestFixtures.INVITE_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.inviteCommand;
import static com.crateo.verification.core.VerificationTestFixtures.resetCommand;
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
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.api.dto.command.UseInviteCommand;
import com.crateo.verification.api.dto.command.UsePasswordResetCommand;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.dto.query.InviteCheckQuery;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.InviteCheckResult;
import com.crateo.verification.api.dto.result.StartChallengeResult;
import com.crateo.verification.api.dto.result.TokenCheckResult;
import com.crateo.verification.api.dto.result.UseInviteResult;
import com.crateo.verification.api.dto.result.UsePasswordResetResult;
import com.crateo.verification.api.dto.result.VerifyEmailResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import com.crateo.verification.core.service.ChallengeEmailService;
import com.crateo.verification.core.service.VerificationChallengeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalVerificationApi}: starting hands the command to {@code ChallengeEmailService}, which
 * manages its own scope; verifying, using a reset or invite token and checking run in the system scope, since a token
 * belongs to a user or an invite rather than a business, and refuse a caller that holds a business's scope.
 */
class LocalVerificationApiTest {

    private final ChallengeEmailService challengeEmailService = mock(ChallengeEmailService.class);
    private final VerificationChallengeService verificationChallengeService = mock(VerificationChallengeService.class);
    private final LocalVerificationApi localVerificationApi =
            new LocalVerificationApi(challengeEmailService, verificationChallengeService);
    private final VerifyEmailCommand verifyCommand = new VerifyEmailCommand(IdempotencyKey.of(Ids.newId()), TOKEN);
    private final UsePasswordResetCommand useResetCommand = new UsePasswordResetCommand(TOKEN);
    private final UseInviteCommand useInviteCommand = new UseInviteCommand(TOKEN);
    private final TokenCheckQuery query = new TokenCheckQuery(VerificationPurpose.EMAIL_VERIFICATION, TOKEN);
    private final InviteCheckQuery inviteQuery = new InviteCheckQuery(TOKEN);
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
        StartChallengeResult started = new StartChallengeResult(Ids.newId(), NOW.plus(TTL));
        when(challengeEmailService.startEmailVerification(command, EmailTemplate.EMAIL_VERIFICATION))
                .thenAnswer(invocation -> {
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
        StartChallengeResult started = new StartChallengeResult(Ids.newId(), NOW.plus(TTL));
        when(challengeEmailService.startEmailVerification(command, EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS))
                .thenAnswer(invocation -> {
                    assertThat(TenantContext.isSystem()).isFalse();
                    return started;
                });

        assertThat(localVerificationApi.startAccountExistsVerification(command)).isSameAs(started);
    }

    /**
     * Verifies {@code startPasswordReset} hands the command to the service outside any scope and returns its result.
     */
    @Test
    void startPasswordResetHandsOverWithoutAScope() {
        StartPasswordResetCommand command = resetCommand(Ids.newId());
        StartChallengeResult started = new StartChallengeResult(Ids.newId(), NOW.plus(RESET_TTL));
        when(challengeEmailService.startPasswordReset(command)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            return started;
        });

        assertThat(localVerificationApi.startPasswordReset(command)).isSameAs(started);
    }

    /**
     * Verifies {@code usePasswordReset} uses the token in the system scope and returns the service's result.
     */
    @Test
    void usesPasswordResetInTheSystemScope() {
        UsePasswordResetResult used = new UsePasswordResetResult(Ids.newId());
        when(verificationChallengeService.usePasswordReset(useResetCommand)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return used;
        });

        assertThat(localVerificationApi.usePasswordReset(useResetCommand)).isSameAs(used);
    }

    /**
     * Verifies {@code startInvite} hands the command to the service outside any scope and returns its result.
     */
    @Test
    void startInviteHandsOverWithoutAScope() {
        StartInviteCommand command = inviteCommand(Ids.newId());
        StartChallengeResult started = new StartChallengeResult(Ids.newId(), NOW.plus(INVITE_TTL));
        when(challengeEmailService.startInvite(command)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            return started;
        });

        assertThat(localVerificationApi.startInvite(command)).isSameAs(started);
    }

    /**
     * Verifies {@code useInvite} uses the token in the system scope and returns the service's result.
     */
    @Test
    void usesInviteInTheSystemScope() {
        UseInviteResult used = new UseInviteResult(Ids.newId());
        when(verificationChallengeService.useInvite(useInviteCommand)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return used;
        });

        assertThat(localVerificationApi.useInvite(useInviteCommand)).isSameAs(used);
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
     * Verifies {@code checkInvite} checks the token in the system scope and returns the service's result.
     */
    @Test
    void checksInviteInTheSystemScope() {
        InviteCheckResult checked = InviteCheckResult.accepted(Ids.newId(), NOW.plus(INVITE_TTL));
        when(verificationChallengeService.checkInvite(inviteQuery)).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            return checked;
        });

        assertThat(localVerificationApi.checkInvite(inviteQuery)).isSameAs(checked);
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
        assertThatThrownBy(() -> TenantContext.runAs(business, () ->
                localVerificationApi.usePasswordReset(useResetCommand)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAs(business, () -> localVerificationApi.useInvite(useInviteCommand)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TenantContext.runAs(business, () -> localVerificationApi.checkInvite(inviteQuery)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(verificationChallengeService);
    }
}
