package com.crateo.verification.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.verification.core.VerificationTestFixtures.CLOCK;
import static com.crateo.verification.core.VerificationTestFixtures.INVITE_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.PROPERTIES;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.inviteCommand;
import static com.crateo.verification.core.VerificationTestFixtures.resetCommand;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.ChallengeConstants.DETAIL_TOKEN_INVALID;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_EMAIL_VERIFICATION;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_INVITE;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_PASSWORD_RESET;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_VERIFY_EMAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.verification.api.VerificationErrorCode;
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
import com.crateo.verification.core.entity.VerificationChallenge;
import com.crateo.verification.core.model.OpenChallenge;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/**
 * Unit tests for {@code VerificationChallengeServiceImpl}: issuing replaces the user's open challenges of the same
 * purpose and stores the new one once per key; verifying and using a reset token find the open challenge by the
 * token's hash and use it with a conditional update, refusing an unknown token and one a concurrent call used first; a
 * reset or invite token is never replayed, so a used one is refused every time; checking reports an open challenge's
 * expiry and nothing else.
 */
class VerificationChallengeServiceImplTest {

    private static final int WORK_ARGUMENT = 4;
    private static final int ONE_ROW = 1;
    private static final int REPLACED = 2;
    private static final String PURPOSE = VerificationPurpose.EMAIL_VERIFICATION.name();
    private static final String RESET_PURPOSE = VerificationPurpose.PASSWORD_RESET.name();
    private static final String INVITE_PURPOSE = VerificationPurpose.INVITE.name();

    private final VerificationChallengeRepo verificationChallengeRepo = mock(VerificationChallengeRepo.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final VerificationChallengeServiceImpl verificationChallengeServiceImpl =
            new VerificationChallengeServiceImpl(CLOCK, PROPERTIES, verificationChallengeRepo, commandIdempotency);
    private final UUID userId = Ids.newId();
    private final UUID inviteId = Ids.newId();
    private final UUID challengeId = Ids.newId();
    private final VerifyEmailCommand verifyCommand = new VerifyEmailCommand(IdempotencyKey.of(Ids.newId()), TOKEN);
    private final UsePasswordResetCommand useResetCommand = new UsePasswordResetCommand(TOKEN);
    private final UseInviteCommand useInviteCommand = new UseInviteCommand(TOKEN);

    /**
     * Verifies the first {@code issueEmailVerification} runs under {@code OPERATION_START_EMAIL_VERIFICATION} and the
     * command's key, closes the user's open challenges before storing the new one, and returns the new challenge's ID
     * with an expiry one TTL from now.
     */
    @Test
    void firstIssueReplacesOpenChallengesAndStoresTheNewOne() {
        StartEmailVerificationCommand command = startCommand(userId);
        runWork(OPERATION_START_EMAIL_VERIFICATION, command.idempotencyKey(), command,
                StartChallengeResult.class);
        when(verificationChallengeRepo.revokeOpen(NOW, userId, PURPOSE)).thenReturn(REPLACED);

        StartChallengeResult result =
                verificationChallengeServiceImpl.issueEmailVerification(challengeId, command, TOKEN_HASH);

        assertThat(result).isEqualTo(new StartChallengeResult(challengeId, NOW.plus(TTL)));
        InOrder order = inOrder(verificationChallengeRepo);
        order.verify(verificationChallengeRepo).revokeOpen(NOW, userId, PURPOSE);
        ArgumentCaptor<VerificationChallenge> saved = ArgumentCaptor.forClass(VerificationChallenge.class);
        order.verify(verificationChallengeRepo).save(saved.capture());
        VerificationChallenge challenge = saved.getValue();
        assertThat(challenge.getId()).isEqualTo(challengeId);
        assertThat(challenge.getSubjectId()).isEqualTo(userId);
        assertThat(challenge.getPurpose()).isEqualTo(VerificationPurpose.EMAIL_VERIFICATION);
        assertThat(challenge.getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(challenge.getCreatedAt()).isEqualTo(NOW);
        assertThat(challenge.getExpiresAt()).isEqualTo(NOW.plus(TTL));
    }

    /**
     * Verifies a repeated {@code issueEmailVerification} returns the stored result, whose ID is the first call's, and
     * stores and replaces nothing.
     */
    @Test
    void repeatIssueReturnsStoredResult() {
        StartEmailVerificationCommand command = startCommand(userId);
        StartChallengeResult stored = new StartChallengeResult(Ids.newId(), NOW.plus(TTL));
        when(commandIdempotency.call(eq(OPERATION_START_EMAIL_VERIFICATION), eq(command.idempotencyKey()),
                eq(command), eq(StartChallengeResult.class), any())).thenReturn(stored);

        StartChallengeResult result =
                verificationChallengeServiceImpl.issueEmailVerification(challengeId, command, TOKEN_HASH);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(verificationChallengeRepo);
    }

    /**
     * Verifies {@code verifyEmail} runs under {@code OPERATION_VERIFY_EMAIL}, finds the open email-verification
     * challenge by the token's hash, uses it by ID at the same instant, and returns its user.
     */
    @Test
    void verifyEmailUsesTheOpenChallenge() {
        runWork(OPERATION_VERIFY_EMAIL, verifyCommand.idempotencyKey(), verifyCommand, VerifyEmailResult.class);
        stubFindOpen(new OpenChallenge(challengeId, userId, NOW.plus(TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);

        VerifyEmailResult result = verificationChallengeServiceImpl.verifyEmail(verifyCommand);

        assertThat(result).isEqualTo(new VerifyEmailResult(userId));
        verify(verificationChallengeRepo).consume(NOW, challengeId);
    }

    /**
     * Verifies a token with no open challenge (unknown, expired, used or replaced) is refused with
     * {@code VERIFICATION_TOKEN_INVALID}, without trying to use anything.
     */
    @Test
    void verifyEmailRefusesATokenWithNoOpenChallenge() {
        runWork(OPERATION_VERIFY_EMAIL, verifyCommand.idempotencyKey(), verifyCommand, VerifyEmailResult.class);
        stubFindOpen(null);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.verifyEmail(verifyCommand)));
        verify(verificationChallengeRepo, never()).consume(any(), any());
    }

    /**
     * Verifies a challenge used by a concurrent call between the lookup and the update is refused with
     * {@code VERIFICATION_TOKEN_INVALID}, so of two calls with one token only one succeeds.
     */
    @Test
    void verifyEmailRefusesAChallengeUsedConcurrently() {
        runWork(OPERATION_VERIFY_EMAIL, verifyCommand.idempotencyKey(), verifyCommand, VerifyEmailResult.class);
        stubFindOpen(new OpenChallenge(challengeId, userId, NOW.plus(TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(NO_ROWS_CHANGED);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.verifyEmail(verifyCommand)));
    }

    /**
     * Verifies a repeated {@code verifyEmail} returns the stored result without reading or using a challenge.
     */
    @Test
    void repeatVerifyEmailReturnsStoredResult() {
        VerifyEmailResult stored = new VerifyEmailResult(userId);
        when(commandIdempotency.call(eq(OPERATION_VERIFY_EMAIL), eq(verifyCommand.idempotencyKey()),
                eq(verifyCommand), eq(VerifyEmailResult.class), any())).thenReturn(stored);

        assertThat(verificationChallengeServiceImpl.verifyEmail(verifyCommand)).isSameAs(stored);
        verifyNoInteractions(verificationChallengeRepo);
    }

    /**
     * Verifies the first {@code issuePasswordReset} runs under {@code OPERATION_START_PASSWORD_RESET} and the
     * command's key, closes only the user's open password-reset challenges before storing the new one, and returns
     * the new challenge's ID with an expiry one reset TTL from now.
     */
    @Test
    void firstIssuePasswordResetReplacesOpenResetChallenges() {
        StartPasswordResetCommand command = resetCommand(userId);
        runWork(OPERATION_START_PASSWORD_RESET, command.idempotencyKey(), command, StartChallengeResult.class);

        StartChallengeResult result =
                verificationChallengeServiceImpl.issuePasswordReset(challengeId, command, TOKEN_HASH);

        assertThat(result).isEqualTo(new StartChallengeResult(challengeId, NOW.plus(RESET_TTL)));
        InOrder order = inOrder(verificationChallengeRepo);
        order.verify(verificationChallengeRepo).revokeOpen(NOW, userId, RESET_PURPOSE);
        ArgumentCaptor<VerificationChallenge> saved = ArgumentCaptor.forClass(VerificationChallenge.class);
        order.verify(verificationChallengeRepo).save(saved.capture());
        VerificationChallenge challenge = saved.getValue();
        assertThat(challenge.getId()).isEqualTo(challengeId);
        assertThat(challenge.getPurpose()).isEqualTo(VerificationPurpose.PASSWORD_RESET);
        assertThat(challenge.getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(challenge.getExpiresAt()).isEqualTo(NOW.plus(RESET_TTL));
    }

    /**
     * Verifies a repeated {@code issuePasswordReset} returns the stored result and stores and replaces nothing.
     */
    @Test
    void repeatIssuePasswordResetReturnsStoredResult() {
        StartPasswordResetCommand command = resetCommand(userId);
        StartChallengeResult stored = new StartChallengeResult(Ids.newId(), NOW.plus(RESET_TTL));
        when(commandIdempotency.call(eq(OPERATION_START_PASSWORD_RESET), eq(command.idempotencyKey()),
                eq(command), eq(StartChallengeResult.class), any())).thenReturn(stored);

        assertThat(verificationChallengeServiceImpl.issuePasswordReset(challengeId, command, TOKEN_HASH))
                .isSameAs(stored);
        verifyNoInteractions(verificationChallengeRepo);
    }

    /**
     * Verifies {@code usePasswordReset} finds the open password-reset challenge by the token's hash, uses it by ID and
     * returns its user, without going through {@code CommandIdempotency}.
     */
    @Test
    void usePasswordResetUsesTheOpenResetChallenge() {
        stubFindOpen(RESET_PURPOSE, new OpenChallenge(challengeId, userId, NOW.plus(RESET_TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);

        UsePasswordResetResult result = verificationChallengeServiceImpl.usePasswordReset(useResetCommand);

        assertThat(result).isEqualTo(new UsePasswordResetResult(userId));
        verify(verificationChallengeRepo).consume(NOW, challengeId);
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies a used reset token is refused on the next call, so its link can never change a password twice: once
     * used, its challenge is no longer open, and nothing replays the first result.
     */
    @Test
    void usePasswordResetRefusesAUsedTokenEveryTime() {
        when(verificationChallengeRepo.findOpen(eq(NOW), eq(RESET_PURPOSE), aryEq(TOKEN_HASH)))
                .thenReturn(Optional.of(new OpenChallenge(challengeId, userId, NOW.plus(RESET_TTL))), Optional.empty());
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);
        verificationChallengeServiceImpl.usePasswordReset(useResetCommand);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.usePasswordReset(useResetCommand)));
        verify(verificationChallengeRepo).consume(NOW, challengeId);
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies a reset token with no open challenge is refused with {@code VERIFICATION_TOKEN_INVALID}, looked up only
     * as a password-reset token, so an email-verification token never resets a password.
     */
    @Test
    void usePasswordResetRefusesATokenWithNoOpenResetChallenge() {
        stubFindOpen(RESET_PURPOSE, null);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.usePasswordReset(useResetCommand)));
        verify(verificationChallengeRepo, never()).findOpen(any(), eq(PURPOSE), any());
        verify(verificationChallengeRepo, never()).consume(any(), any());
    }

    /**
     * Verifies a reset challenge used by a concurrent call between the lookup and the update is refused.
     */
    @Test
    void usePasswordResetRefusesAChallengeUsedConcurrently() {
        stubFindOpen(RESET_PURPOSE, new OpenChallenge(challengeId, userId, NOW.plus(RESET_TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(NO_ROWS_CHANGED);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.usePasswordReset(useResetCommand)));
    }

    /**
     * Verifies the first {@code issueInvite} runs under {@code OPERATION_START_INVITE} and the command's key, closes
     * only the invite's open invite challenges before storing the new one for the invite, and returns the new
     * challenge's ID with an expiry one invite TTL from now.
     */
    @Test
    void firstIssueInviteReplacesTheInvitesOpenChallenges() {
        StartInviteCommand command = inviteCommand(inviteId);
        runWork(OPERATION_START_INVITE, command.idempotencyKey(), command, StartChallengeResult.class);

        StartChallengeResult result = verificationChallengeServiceImpl.issueInvite(challengeId, command, TOKEN_HASH);

        assertThat(result).isEqualTo(new StartChallengeResult(challengeId, NOW.plus(INVITE_TTL)));
        InOrder order = inOrder(verificationChallengeRepo);
        order.verify(verificationChallengeRepo).revokeOpen(NOW, inviteId, INVITE_PURPOSE);
        ArgumentCaptor<VerificationChallenge> saved = ArgumentCaptor.forClass(VerificationChallenge.class);
        order.verify(verificationChallengeRepo).save(saved.capture());
        VerificationChallenge challenge = saved.getValue();
        assertThat(challenge.getId()).isEqualTo(challengeId);
        assertThat(challenge.getSubjectId()).isEqualTo(inviteId);
        assertThat(challenge.getPurpose()).isEqualTo(VerificationPurpose.INVITE);
        assertThat(challenge.getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(challenge.getExpiresAt()).isEqualTo(NOW.plus(INVITE_TTL));
    }

    /**
     * Verifies a repeated {@code issueInvite} returns the stored result and stores and replaces nothing.
     */
    @Test
    void repeatIssueInviteReturnsStoredResult() {
        StartInviteCommand command = inviteCommand(inviteId);
        StartChallengeResult stored = new StartChallengeResult(Ids.newId(), NOW.plus(INVITE_TTL));
        when(commandIdempotency.call(eq(OPERATION_START_INVITE), eq(command.idempotencyKey()),
                eq(command), eq(StartChallengeResult.class), any())).thenReturn(stored);

        assertThat(verificationChallengeServiceImpl.issueInvite(challengeId, command, TOKEN_HASH)).isSameAs(stored);
        verifyNoInteractions(verificationChallengeRepo);
    }

    /**
     * Verifies {@code useInvite} finds the open invite challenge by the token's hash, uses it by ID and returns its
     * invite, without going through {@code CommandIdempotency}.
     */
    @Test
    void useInviteUsesTheOpenInviteChallenge() {
        stubFindOpen(INVITE_PURPOSE, new OpenChallenge(challengeId, inviteId, NOW.plus(INVITE_TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);

        UseInviteResult result = verificationChallengeServiceImpl.useInvite(useInviteCommand);

        assertThat(result).isEqualTo(new UseInviteResult(inviteId));
        verify(verificationChallengeRepo).consume(NOW, challengeId);
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies a used invite token is refused on the next call, so its link can never accept an invite twice.
     */
    @Test
    void useInviteRefusesAUsedTokenEveryTime() {
        when(verificationChallengeRepo.findOpen(eq(NOW), eq(INVITE_PURPOSE), aryEq(TOKEN_HASH)))
                .thenReturn(Optional.of(new OpenChallenge(challengeId, inviteId, NOW.plus(INVITE_TTL))),
                        Optional.empty());
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);
        verificationChallengeServiceImpl.useInvite(useInviteCommand);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.useInvite(useInviteCommand)));
        verify(verificationChallengeRepo).consume(NOW, challengeId);
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies an invite token with no open challenge is refused, looked up only as an invite token, so no other
     * kind of token accepts an invite.
     */
    @Test
    void useInviteRefusesATokenWithNoOpenInviteChallenge() {
        stubFindOpen(INVITE_PURPOSE, null);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.useInvite(useInviteCommand)));
        verify(verificationChallengeRepo, never()).findOpen(any(), eq(PURPOSE), any());
        verify(verificationChallengeRepo, never()).findOpen(any(), eq(RESET_PURPOSE), any());
        verify(verificationChallengeRepo, never()).consume(any(), any());
    }

    /**
     * Verifies {@code check} accepts a token with an open challenge, reporting its expiry, and changes nothing.
     */
    @Test
    void checkAcceptsAnOpenChallenge() {
        stubFindOpen(new OpenChallenge(challengeId, userId, NOW.plus(TTL)));

        TokenCheckResult result = verificationChallengeServiceImpl.check(
                new TokenCheckQuery(VerificationPurpose.EMAIL_VERIFICATION, TOKEN));

        assertThat(result).isEqualTo(TokenCheckResult.accepted(NOW.plus(TTL)));
        verify(verificationChallengeRepo, never()).consume(any(), any());
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies {@code check} refuses a token with no open challenge, without saying why.
     */
    @Test
    void checkRefusesATokenWithNoOpenChallenge() {
        stubFindOpen(null);

        TokenCheckResult result = verificationChallengeServiceImpl.check(
                new TokenCheckQuery(VerificationPurpose.EMAIL_VERIFICATION, TOKEN));

        assertThat(result).isEqualTo(TokenCheckResult.refused());
    }

    /**
     * Verifies {@code checkInvite} accepts a token with an open invite challenge, reporting its invite and expiry, and
     * changes nothing.
     */
    @Test
    void checkInviteAcceptsAnOpenInviteChallenge() {
        stubFindOpen(INVITE_PURPOSE, new OpenChallenge(challengeId, inviteId, NOW.plus(INVITE_TTL)));

        InviteCheckResult result = verificationChallengeServiceImpl.checkInvite(new InviteCheckQuery(TOKEN));

        assertThat(result).isEqualTo(InviteCheckResult.accepted(inviteId, NOW.plus(INVITE_TTL)));
        verify(verificationChallengeRepo, never()).consume(any(), any());
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies {@code checkInvite} refuses a token with no open invite challenge, looked up only as an invite token,
     * so another kind of token never reveals a subject.
     */
    @Test
    void checkInviteRefusesATokenWithNoOpenInviteChallenge() {
        stubFindOpen(INVITE_PURPOSE, null);

        InviteCheckResult result = verificationChallengeServiceImpl.checkInvite(new InviteCheckQuery(TOKEN));

        assertThat(result).isEqualTo(InviteCheckResult.refused());
        verify(verificationChallengeRepo, never()).findOpen(any(), eq(PURPOSE), any());
        verify(verificationChallengeRepo, never()).findOpen(any(), eq(RESET_PURPOSE), any());
    }

    /**
     * Makes {@code CommandIdempotency.call} run its work, as it does on a first call for {@code key}.
     *
     * @param operation  the expected operation
     * @param key        the expected key
     * @param request    the expected request
     * @param resultType the expected result type
     * @param <R>        the result type
     */
    private <R> void runWork(String operation, IdempotencyKey key, Object request, Class<R> resultType) {
        when(commandIdempotency.call(eq(operation), eq(key), eq(request), eq(resultType), any()))
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());
    }

    /**
     * Makes the open-challenge lookup for {@code TOKEN}'s hash, as an email-verification token at {@code NOW},
     * find {@code challenge}, or nothing when it is {@code null}.
     *
     * @param challenge what the lookup finds, or {@code null} for nothing
     */
    private void stubFindOpen(@Nullable OpenChallenge challenge) {
        stubFindOpen(PURPOSE, challenge);
    }

    /**
     * Does what {@code stubFindOpen(OpenChallenge)} does, for a token issued for {@code purpose}.
     *
     * @param purpose   the stored purpose the lookup filters on
     * @param challenge what the lookup finds, or {@code null} for nothing
     */
    private void stubFindOpen(String purpose, @Nullable OpenChallenge challenge) {
        when(verificationChallengeRepo.findOpen(eq(NOW), eq(purpose), aryEq(TOKEN_HASH)))
                .thenReturn(Optional.ofNullable(challenge));
    }

    /**
     * Asserts {@code thrown} is {@code VERIFICATION_TOKEN_INVALID} with {@code DETAIL_TOKEN_INVALID}.
     *
     * @param thrown what the call threw
     */
    private static void assertTokenInvalid(Throwable thrown) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(DETAIL_TOKEN_INVALID);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(VerificationErrorCode.TOKEN_INVALID);
    }
}
