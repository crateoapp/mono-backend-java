package com.crateo.verification.core.service.impl;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_BUSINESS_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITER_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_INVITE_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_RESET_URL;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.verification.core.VerificationTestFixtures.BUSINESS_NAME;
import static com.crateo.verification.core.VerificationTestFixtures.EMAIL;
import static com.crateo.verification.core.VerificationTestFixtures.FIRST_NAME;
import static com.crateo.verification.core.VerificationTestFixtures.INVITER_NAME;
import static com.crateo.verification.core.VerificationTestFixtures.INVITE_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.INVITE_URL;
import static com.crateo.verification.core.VerificationTestFixtures.LINK_URL;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.PROPERTIES;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_URL;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.inviteCommand;
import static com.crateo.verification.core.VerificationTestFixtures.resetCommand;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_EMAIL_VERIFICATION;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_INVITE;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_PASSWORD_RESET;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_URL_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.api.dto.result.StartChallengeResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import com.crateo.verification.core.component.VerificationTokens;
import com.crateo.verification.core.model.ChallengeIssue;
import com.crateo.verification.core.model.IdempotentRequest;
import com.crateo.verification.core.service.VerificationChallengeService;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.QueryTimeoutException;

/**
 * Unit tests for {@code ChallengeEmailServiceImpl}: a first call stores the challenge in the system scope, then,
 * outside it, queues the email with the link and keyed by the challenge; a repeat sends nothing, since its token was
 * never stored; a caller holding a business's scope is refused before anything happens. Password reset and invite run
 * the same flow with their own purpose, operation, template, parameters and page.
 */
class ChallengeEmailServiceImplTest {

    private static final int ISSUE_ARGUMENT = 0;
    private static final String DATABASE_DOWN = "database down";
    private static final EmailTemplate TEMPLATE = EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS;

    private final NotificationApi notificationApi = mock(NotificationApi.class);
    private final VerificationTokens verificationTokens = mock(VerificationTokens.class);
    private final VerificationChallengeService verificationChallengeService = mock(VerificationChallengeService.class);
    private final ChallengeEmailServiceImpl challengeEmailServiceImpl = new ChallengeEmailServiceImpl(
            PROPERTIES, notificationApi, verificationTokens, verificationChallengeService);
    private final UUID userId = Ids.newId();
    private final UUID inviteId = Ids.newId();
    private final StartEmailVerificationCommand command = startCommand(userId);
    private final StartPasswordResetCommand resetCommand = resetCommand(userId);
    private final StartInviteCommand inviteCommand = inviteCommand(inviteId);

    /**
     * Verifies no test leaves a scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies a first call stores an email-verification challenge for the user under
     * {@code OPERATION_START_EMAIL_VERIFICATION} in the system scope, then queues the email outside that scope, with
     * the given template rather than a fixed one (here {@code EMAIL_VERIFICATION_ACCOUNT_EXISTS}), keyed by the stored
     * challenge, to the user's address, with their first name and the link: the page's URL with the token in the
     * fragment.
     */
    @Test
    void firstCallStoresChallengeThenQueuesEmail() {
        stubFirstIssue(TTL);

        StartChallengeResult result = challengeEmailServiceImpl.startEmailVerification(command, TEMPLATE);

        assertIssued(VerificationPurpose.EMAIL_VERIFICATION, userId,
                new IdempotentRequest(OPERATION_START_EMAIL_VERIFICATION, command.idempotencyKey(), command));
        SendEmailCommand email = sentEmail();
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
        StartChallengeResult stored = stubRepeatIssue(TTL);

        StartChallengeResult result = challengeEmailServiceImpl.startEmailVerification(command, TEMPLATE);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(notificationApi);
    }

    /**
     * Verifies a failure storing the challenge reaches the caller and no email is queued.
     */
    @Test
    void storeFailureSendsNothing() {
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issueChallenge(any())).thenThrow(new QueryTimeoutException(DATABASE_DOWN));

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
     * Verifies a first password reset stores a reset challenge for the user under
     * {@code OPERATION_START_PASSWORD_RESET}, then queues the {@code PASSWORD_RESET} email, keyed by the challenge,
     * with the first name and the reset page's link.
     */
    @Test
    void firstResetStoresChallengeThenQueuesResetEmail() {
        stubFirstIssue(RESET_TTL);

        StartChallengeResult result = challengeEmailServiceImpl.startPasswordReset(resetCommand);

        assertIssued(VerificationPurpose.PASSWORD_RESET, userId,
                new IdempotentRequest(OPERATION_START_PASSWORD_RESET, resetCommand.idempotencyKey(), resetCommand));
        SendEmailCommand email = sentEmail();
        assertThat(email.idempotencyKey()).isEqualTo(IdempotencyKey.of(result.challengeId()));
        assertThat(email.template()).isEqualTo(EmailTemplate.PASSWORD_RESET);
        assertThat(email.recipient()).isEqualTo(EMAIL);
        assertThat(email.params()).isEqualTo(Map.of(PARAM_FIRST_NAME, FIRST_NAME,
                PARAM_RESET_URL, String.format(VERIFICATION_URL_FORMAT, RESET_URL, TOKEN)));
        assertThat(result.expiresAt()).isEqualTo(NOW.plus(RESET_TTL));
    }

    /**
     * Verifies a repeated password reset returns the first call's result and sends nothing.
     */
    @Test
    void repeatResetSendsNothing() {
        StartChallengeResult stored = stubRepeatIssue(RESET_TTL);

        assertThat(challengeEmailServiceImpl.startPasswordReset(resetCommand)).isSameAs(stored);
        verifyNoInteractions(notificationApi);
    }

    /**
     * Verifies a first invite stores an invite challenge for the invite under {@code OPERATION_START_INVITE}, then
     * queues the {@code INVITE} email, keyed by the challenge, to the invitee, with the inviter's and business's names
     * and the invite page's link.
     */
    @Test
    void firstInviteStoresChallengeThenQueuesInviteEmail() {
        stubFirstIssue(INVITE_TTL);

        StartChallengeResult result = challengeEmailServiceImpl.startInvite(inviteCommand);

        assertIssued(VerificationPurpose.INVITE, inviteId,
                new IdempotentRequest(OPERATION_START_INVITE, inviteCommand.idempotencyKey(), inviteCommand));
        SendEmailCommand email = sentEmail();
        assertThat(email.idempotencyKey()).isEqualTo(IdempotencyKey.of(result.challengeId()));
        assertThat(email.template()).isEqualTo(EmailTemplate.INVITE);
        assertThat(email.recipient()).isEqualTo(EMAIL);
        assertThat(email.params()).isEqualTo(Map.of(PARAM_INVITER_NAME, INVITER_NAME,
                PARAM_BUSINESS_NAME, BUSINESS_NAME,
                PARAM_INVITE_URL, String.format(VERIFICATION_URL_FORMAT, INVITE_URL, TOKEN)));
        assertThat(result.expiresAt()).isEqualTo(NOW.plus(INVITE_TTL));
    }

    /**
     * Verifies a repeated invite returns the first call's result and sends nothing.
     */
    @Test
    void repeatInviteSendsNothing() {
        StartChallengeResult stored = stubRepeatIssue(INVITE_TTL);

        assertThat(challengeEmailServiceImpl.startInvite(inviteCommand)).isSameAs(stored);
        verifyNoInteractions(notificationApi);
    }

    /**
     * Makes {@code TOKEN} the generated token, and {@code issueChallenge} store this call's challenge, checking it
     * runs in the system scope, and the email queue check it runs outside that scope.
     *
     * @param ttl how long the stored challenge works
     */
    private void stubFirstIssue(Duration ttl) {
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issueChallenge(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isTrue();
            ChallengeIssue issue = invocation.getArgument(ISSUE_ARGUMENT);
            return new StartChallengeResult(issue.challengeId(), NOW.plus(ttl));
        });
        when(notificationApi.sendEmail(any())).thenAnswer(invocation -> {
            assertThat(TenantContext.isSystem()).isFalse();
            return new SendEmailResult(Ids.newId());
        });
    }

    /**
     * Makes {@code TOKEN} the generated token, and {@code issueChallenge} return a first call's stored result, as on
     * a repeat.
     *
     * @param ttl how long the stored challenge works
     * @return the stored result
     */
    private StartChallengeResult stubRepeatIssue(Duration ttl) {
        StartChallengeResult stored = new StartChallengeResult(Ids.newId(), NOW.plus(ttl));
        when(verificationTokens.generate()).thenReturn(TOKEN);
        when(verificationChallengeService.issueChallenge(any())).thenReturn(stored);
        return stored;
    }

    /**
     * Asserts the one {@code issueChallenge} call stored a {@code purpose} challenge for {@code subjectId} with
     * {@code TOKEN_HASH}, under {@code idempotentRequest}.
     *
     * @param purpose           the expected purpose
     * @param subjectId         the expected subject
     * @param idempotentRequest the expected operation, key and request
     */
    private void assertIssued(VerificationPurpose purpose, UUID subjectId, IdempotentRequest idempotentRequest) {
        ArgumentCaptor<ChallengeIssue> issued = ArgumentCaptor.forClass(ChallengeIssue.class);
        verify(verificationChallengeService).issueChallenge(issued.capture());
        ChallengeIssue issue = issued.getValue();
        assertThat(issue.purpose()).isEqualTo(purpose);
        assertThat(issue.subjectId()).isEqualTo(subjectId);
        assertThat(issue.tokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(issue.idempotentRequest()).isEqualTo(idempotentRequest);
    }

    /**
     * Returns the one email queued with {@code NotificationApi.sendEmail}.
     *
     * @return the queued email
     */
    private SendEmailCommand sentEmail() {
        ArgumentCaptor<SendEmailCommand> sent = ArgumentCaptor.forClass(SendEmailCommand.class);
        verify(notificationApi).sendEmail(sent.capture());
        return sent.getValue();
    }
}
