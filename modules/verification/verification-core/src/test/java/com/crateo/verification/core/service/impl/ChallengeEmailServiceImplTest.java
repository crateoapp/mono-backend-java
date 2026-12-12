package com.crateo.verification.core.service.impl;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_RESET_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.verification.core.VerificationTestFixtures.EMAIL;
import static com.crateo.verification.core.VerificationTestFixtures.FIRST_NAME;
import static com.crateo.verification.core.VerificationTestFixtures.LINK_URL;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.PROPERTIES;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_URL;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.resetCommand;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_URL_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.dto.result.SendEmailResult;
import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.api.dto.result.StartEmailVerificationResult;
import com.crateo.verification.api.dto.result.StartPasswordResetResult;
import com.crateo.verification.core.component.VerificationTokens;
import com.crateo.verification.core.service.VerificationChallengeService;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.QueryTimeoutException;

/**
 * Unit tests for {@code ChallengeEmailServiceImpl}: a first call stores the challenge in the system scope, then,
 * outside it, queues the email with the link and keyed by the challenge; a repeat sends nothing, since its token was
 * never stored; a caller holding a business's scope is refused before anything happens. Password reset runs the same
 * flow with its own challenge, template and page.
 */
class ChallengeEmailServiceImplTest {

    private static final int CHALLENGE_ID_ARGUMENT = 0;
    private static final String DATABASE_DOWN = "database down";
    private static final EmailTemplate TEMPLATE = EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS;

    private final NotificationApi notificationApi = mock(NotificationApi.class);
    private final VerificationTokens verificationTokens = mock(VerificationTokens.class);
    private final VerificationChallengeService verificationChallengeService = mock(VerificationChallengeService.class);
    private final ChallengeEmailServiceImpl challengeEmailServiceImpl = new ChallengeEmailServiceImpl(
            PROPERTIES, notificationApi, verificationTokens, verificationChallengeService);
    private final UUID userId = Ids.newId();
    private final StartEmailVerificationCommand command = startCommand(userId);
    private final StartPasswordResetCommand resetCommand = resetCommand(userId);

    /**
     * Verifies no test leaves a scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies a first call stores the challenge with the token's hash in the system scope, then queues the email
     * outside that scope, with the given template rather than a fixed one (here
     * {@code EMAIL_VERIFICATION_ACCOUNT_EXISTS}), keyed by the stored challenge, to the user's address, with their
     * first name and the link: the page's URL with the token in the fragment.
     */
    @Test
    void firstCallStoresChallengeThenQueuesEmail() {
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issueEmailVerification(any(), eq(command), aryEq(TOKEN_HASH)))
                .thenAnswer(invocation -> {
                    assertThat(TenantContext.isSystem()).isTrue();
                    return new StartEmailVerificationResult(invocation.getArgument(CHALLENGE_ID_ARGUMENT),
                            NOW.plus(TTL));
                });
        when(notificationApi.sendEmail(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            return new SendEmailResult(Ids.newId());
        });

        StartEmailVerificationResult result = challengeEmailServiceImpl.startEmailVerification(command, TEMPLATE);

        ArgumentCaptor<SendEmailCommand> sent = ArgumentCaptor.forClass(SendEmailCommand.class);
        verify(notificationApi).sendEmail(sent.capture());
        SendEmailCommand email = sent.getValue();
        assertThat(email.idempotencyKey()).isEqualTo(IdempotencyKey.of(result.challengeId()));
        assertThat(email.template()).isEqualTo(TEMPLATE);
        assertThat(email.recipient()).isEqualTo(EMAIL);
        assertThat(email.params()).isEqualTo(Map.of(PARAM_FIRST_NAME, FIRST_NAME,
                PARAM_VERIFICATION_URL, String.format(VERIFICATION_URL_FORMAT, LINK_URL, TOKEN)));
        assertThat(result.expiresAt()).isEqualTo(NOW.plus(TTL));
    }

    /**
     * Verifies a repeat, whose stored result names the first call's challenge rather than this call's, returns that
     * result and sends nothing: this call's token was never stored, so its link would not work.
     */
    @Test
    void repeatSendsNothing() {
        StartEmailVerificationResult stored = new StartEmailVerificationResult(Ids.newId(), NOW.plus(TTL));
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issueEmailVerification(any(), eq(command), aryEq(TOKEN_HASH)))
                .thenReturn(stored);

        StartEmailVerificationResult result = challengeEmailServiceImpl.startEmailVerification(command, TEMPLATE);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(notificationApi);
    }

    /**
     * Verifies a failure storing the challenge reaches the caller and no email is queued.
     */
    @Test
    void storeFailureSendsNothing() {
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issueEmailVerification(any(), eq(command), aryEq(TOKEN_HASH)))
                .thenThrow(new QueryTimeoutException(DATABASE_DOWN));

        assertThatThrownBy(() -> challengeEmailServiceImpl.startEmailVerification(command, TEMPLATE))
                .isInstanceOf(QueryTimeoutException.class);
        verifyNoInteractions(notificationApi);
    }

    /**
     * Verifies a caller holding a business's scope is refused before a challenge is stored or an email queued.
     */
    @Test
    void refusesATenantScope() {
        TenantId business = TenantId.of(Ids.newId());
        when(verificationTokens.generate()).thenReturn(TOKEN);

        assertThatThrownBy(() -> TenantContext.runAs(business, () ->
                challengeEmailServiceImpl.startEmailVerification(command, TEMPLATE)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(verificationChallengeService, notificationApi);
    }

    /**
     * Verifies a first password reset stores a reset challenge in the system scope, then queues the
     * {@code PASSWORD_RESET} email outside it, keyed by the challenge, with the first name and the reset page's link.
     */
    @Test
    void firstResetStoresChallengeThenQueuesResetEmail() {
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issuePasswordReset(any(), eq(resetCommand), aryEq(TOKEN_HASH)))
                .thenAnswer(invocation -> {
                    assertThat(TenantContext.isSystem()).isTrue();
                    return new StartPasswordResetResult(invocation.getArgument(CHALLENGE_ID_ARGUMENT),
                            NOW.plus(RESET_TTL));
                });
        when(notificationApi.sendEmail(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            return new SendEmailResult(Ids.newId());
        });

        StartPasswordResetResult result = challengeEmailServiceImpl.startPasswordReset(resetCommand);

        ArgumentCaptor<SendEmailCommand> sent = ArgumentCaptor.forClass(SendEmailCommand.class);
        verify(notificationApi).sendEmail(sent.capture());
        SendEmailCommand email = sent.getValue();
        assertThat(email.idempotencyKey()).isEqualTo(IdempotencyKey.of(result.challengeId()));
        assertThat(email.template()).isEqualTo(EmailTemplate.PASSWORD_RESET);
        assertThat(email.recipient()).isEqualTo(EMAIL);
        assertThat(email.params()).isEqualTo(Map.of(PARAM_FIRST_NAME, FIRST_NAME,
                PARAM_RESET_URL, String.format(VERIFICATION_URL_FORMAT, RESET_URL, TOKEN)));
        assertThat(result.expiresAt()).isEqualTo(NOW.plus(RESET_TTL));
        verify(verificationChallengeService, never()).issueEmailVerification(any(), any(), any());
    }

    /**
     * Verifies a repeated password reset returns the first call's result and sends nothing.
     */
    @Test
    void repeatResetSendsNothing() {
        StartPasswordResetResult stored = new StartPasswordResetResult(Ids.newId(), NOW.plus(RESET_TTL));
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issuePasswordReset(any(), eq(resetCommand), aryEq(TOKEN_HASH)))
                .thenReturn(stored);

        assertThat(challengeEmailServiceImpl.startPasswordReset(resetCommand)).isSameAs(stored);
        verifyNoInteractions(notificationApi);
    }
}
