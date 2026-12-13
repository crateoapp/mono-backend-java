package com.crateo.verification.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.verification.api.VerificationApiConstants.DETAIL_TOKEN_INVALID;
import static com.crateo.verification.core.VerificationTestFixtures.CLOCK;
import static com.crateo.verification.core.VerificationTestFixtures.INVITE_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.PROPERTIES;
import static com.crateo.verification.core.VerificationTestFixtures.RESET_TTL;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_EMAIL_VERIFICATION;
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
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.CheckChallengeResult;
import com.crateo.verification.api.dto.result.StartChallengeResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import com.crateo.verification.core.entity.VerificationChallenge;
import com.crateo.verification.core.model.ChallengeIssue;
import com.crateo.verification.core.model.ChallengeUse;
import com.crateo.verification.core.model.IdempotentRequest;
import com.crateo.verification.core.model.OpenChallenge;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/**
 * Unit tests for {@code VerificationChallengeServiceImpl}: issuing replaces the subject's open challenges of the same
 * purpose and stores the new one once per key, expiring after that purpose's TTL; using finds the open challenge by
 * the token's hash and uses it with a conditional update, idempotently only when asked; checking reports an open
 * challenge's subject and expiry and nothing else.
 */
class VerificationChallengeServiceImplTest {

    private static final int WORK_ARGUMENT = 4;
    private static final int ONE_ROW = 1;
    private static final int REPLACED = 2;
    private static final String PURPOSE = VerificationPurpose.EMAIL_VERIFICATION.name();
    private static final String RESET_PURPOSE = VerificationPurpose.PASSWORD_RESET.name();

    private final VerificationChallengeRepo verificationChallengeRepo = mock(VerificationChallengeRepo.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final VerificationChallengeServiceImpl verificationChallengeServiceImpl =
            new VerificationChallengeServiceImpl(CLOCK, PROPERTIES, verificationChallengeRepo, commandIdempotency);
    private final UUID subjectId = Ids.newId();
    private final UUID challengeId = Ids.newId();
    private final VerifyEmailCommand verifyCommand = new VerifyEmailCommand(IdempotencyKey.of(Ids.newId()), TOKEN);
    private final IdempotentRequest issueRequest = new IdempotentRequest(OPERATION_START_EMAIL_VERIFICATION,
            IdempotencyKey.of(Ids.newId()), startCommand(subjectId));
    private final IdempotentRequest verifyRequest =
            new IdempotentRequest(OPERATION_VERIFY_EMAIL, verifyCommand.idempotencyKey(), verifyCommand);

    /**
     * Returns every purpose with the TTL its challenges get.
     *
     * @return pairs of {@code VerificationPurpose} and {@code Duration}
     */
    static Stream<Arguments> purposeTtls() {
        return Stream.of(
                Arguments.of(VerificationPurpose.EMAIL_VERIFICATION, TTL),
                Arguments.of(VerificationPurpose.PASSWORD_RESET, RESET_TTL),
                Arguments.of(VerificationPurpose.INVITE, INVITE_TTL));
    }

    /**
     * Verifies the first {@code issueChallenge} runs under the request's operation and key, closes the subject's open
     * challenges of the purpose before storing the new one, and returns its ID with an expiry one purpose TTL from
     * now.
     *
     * @param purpose the challenge's purpose
     * @param ttl     the TTL that purpose's challenges get
     */
    @ParameterizedTest
    @MethodSource("purposeTtls")
    void firstIssueReplacesOpenChallengesAndStoresTheNewOne(VerificationPurpose purpose, Duration ttl) {
        runWork(issueRequest, StartChallengeResult.class);
        when(verificationChallengeRepo.revokeOpen(NOW, subjectId, purpose.name())).thenReturn(REPLACED);

        StartChallengeResult result = verificationChallengeServiceImpl.issueChallenge(issue(purpose));

        assertThat(result).isEqualTo(new StartChallengeResult(challengeId, NOW.plus(ttl)));
        InOrder order = inOrder(verificationChallengeRepo);
        order.verify(verificationChallengeRepo).revokeOpen(NOW, subjectId, purpose.name());
        ArgumentCaptor<VerificationChallenge> saved = ArgumentCaptor.forClass(VerificationChallenge.class);
        order.verify(verificationChallengeRepo).save(saved.capture());
        VerificationChallenge challenge = saved.getValue();
        assertThat(challenge.getId()).isEqualTo(challengeId);
        assertThat(challenge.getSubjectId()).isEqualTo(subjectId);
        assertThat(challenge.getPurpose()).isEqualTo(purpose);
        assertThat(challenge.getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(challenge.getCreatedAt()).isEqualTo(NOW);
        assertThat(challenge.getExpiresAt()).isEqualTo(NOW.plus(ttl));
    }

    /**
     * Verifies a repeated {@code issueChallenge} returns the stored result, whose ID is the first call's, and stores
     * and replaces nothing.
     */
    @Test
    void repeatIssueReturnsStoredResult() {
        StartChallengeResult stored = new StartChallengeResult(Ids.newId(), NOW.plus(TTL));
        when(commandIdempotency.call(eq(issueRequest.operation()), eq(issueRequest.idempotencyKey()),
                eq(issueRequest.request()), eq(StartChallengeResult.class), any())).thenReturn(stored);

        StartChallengeResult result =
                verificationChallengeServiceImpl.issueChallenge(issue(VerificationPurpose.EMAIL_VERIFICATION));

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(verificationChallengeRepo);
    }

    /**
     * Verifies an idempotent {@code useChallenge} runs under the request's operation and key, finds the open
     * challenge by the token's hash, uses it by ID at the same instant, and returns its subject.
     */
    @Test
    void idempotentUseUsesTheOpenChallenge() {
        runWork(verifyRequest, UUID.class);
        stubFindOpen(PURPOSE, new OpenChallenge(challengeId, subjectId, NOW.plus(TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);

        UUID result = verificationChallengeServiceImpl.useChallenge(idempotentUse());

        assertThat(result).isEqualTo(subjectId);
        verify(verificationChallengeRepo).consume(NOW, challengeId);
    }

    /**
     * Verifies a repeated idempotent {@code useChallenge} returns the stored subject without reading or using a
     * challenge.
     */
    @Test
    void repeatIdempotentUseReturnsStoredResult() {
        when(commandIdempotency.call(eq(OPERATION_VERIFY_EMAIL), eq(verifyCommand.idempotencyKey()),
                eq(verifyCommand), eq(UUID.class), any())).thenReturn(subjectId);

        assertThat(verificationChallengeServiceImpl.useChallenge(idempotentUse())).isEqualTo(subjectId);
        verifyNoInteractions(verificationChallengeRepo);
    }

    /**
     * Verifies a {@code useChallenge} run once finds the open challenge of its purpose, uses it and returns its
     * subject, without going through {@code CommandIdempotency}.
     */
    @Test
    void useOnceUsesTheOpenChallenge() {
        stubFindOpen(RESET_PURPOSE, new OpenChallenge(challengeId, subjectId, NOW.plus(RESET_TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);

        UUID result = verificationChallengeServiceImpl.useChallenge(resetUse());

        assertThat(result).isEqualTo(subjectId);
        verify(verificationChallengeRepo).consume(NOW, challengeId);
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies a token used once is refused on the next call, since its challenge is no longer open and nothing
     * replays the first result.
     */
    @Test
    void useOnceRefusesAUsedTokenEveryTime() {
        when(verificationChallengeRepo.findOpen(eq(NOW), eq(RESET_PURPOSE), aryEq(TOKEN_HASH)))
                .thenReturn(Optional.of(new OpenChallenge(challengeId, subjectId, NOW.plus(RESET_TTL))),
                        Optional.empty());
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(ONE_ROW);
        verificationChallengeServiceImpl.useChallenge(resetUse());

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.useChallenge(resetUse())));
        verify(verificationChallengeRepo).consume(NOW, challengeId);
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies a token with no open challenge of its purpose is refused with {@code VERIFICATION_TOKEN_INVALID},
     * looked up only for that purpose, without trying to use anything.
     */
    @Test
    void useRefusesATokenWithNoOpenChallenge() {
        stubFindOpen(RESET_PURPOSE, null);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.useChallenge(resetUse())));
        verify(verificationChallengeRepo, never()).findOpen(any(), eq(PURPOSE), any());
        verify(verificationChallengeRepo, never()).consume(any(), any());
    }

    /**
     * Verifies a challenge used by a concurrent call between the lookup and the update is refused with
     * {@code VERIFICATION_TOKEN_INVALID}, so of two calls with one token only one succeeds.
     */
    @Test
    void useRefusesAChallengeUsedConcurrently() {
        stubFindOpen(RESET_PURPOSE, new OpenChallenge(challengeId, subjectId, NOW.plus(RESET_TTL)));
        when(verificationChallengeRepo.consume(NOW, challengeId)).thenReturn(NO_ROWS_CHANGED);

        assertTokenInvalid(catchThrowable(() -> verificationChallengeServiceImpl.useChallenge(resetUse())));
    }

    /**
     * Verifies {@code check} accepts a token with an open challenge, reporting its subject and expiry, and changes
     * nothing.
     */
    @Test
    void checkAcceptsAnOpenChallenge() {
        stubFindOpen(PURPOSE, new OpenChallenge(challengeId, subjectId, NOW.plus(TTL)));

        CheckChallengeResult result = verificationChallengeServiceImpl.check(
                new TokenCheckQuery(VerificationPurpose.EMAIL_VERIFICATION, TOKEN));

        assertThat(result).isEqualTo(CheckChallengeResult.accepted(subjectId, NOW.plus(TTL)));
        verify(verificationChallengeRepo, never()).consume(any(), any());
        verifyNoInteractions(commandIdempotency);
    }

    /**
     * Verifies {@code check} refuses a token with no open challenge, without saying why.
     */
    @Test
    void checkRefusesATokenWithNoOpenChallenge() {
        stubFindOpen(PURPOSE, null);

        CheckChallengeResult result = verificationChallengeServiceImpl.check(
                new TokenCheckQuery(VerificationPurpose.EMAIL_VERIFICATION, TOKEN));

        assertThat(result).isEqualTo(CheckChallengeResult.refused());
    }

    /**
     * Builds the issue of challenge {@code challengeId} for {@code subjectId} and {@code purpose}, under
     * {@code issueRequest}.
     *
     * @param purpose the challenge's purpose
     * @return the issue
     */
    private ChallengeIssue issue(VerificationPurpose purpose) {
        return new ChallengeIssue(challengeId, purpose, subjectId, TOKEN_HASH, issueRequest);
    }

    /**
     * Builds an idempotent use of {@code TOKEN} as an email-verification token, under {@code verifyRequest}.
     *
     * @return the use
     */
    private ChallengeUse idempotentUse() {
        return ChallengeUse.idempotent(TOKEN, VerificationPurpose.EMAIL_VERIFICATION, verifyRequest);
    }

    /**
     * Builds a use of {@code TOKEN} as a password-reset token, run once.
     *
     * @return the use
     */
    private static ChallengeUse resetUse() {
        return ChallengeUse.once(TOKEN, VerificationPurpose.PASSWORD_RESET);
    }

    /**
     * Makes {@code CommandIdempotency.call} run its work, as it does on a first call for {@code request}'s key.
     *
     * @param request    the expected operation, key and request
     * @param resultType the expected result type
     * @param <R>        the result type
     */
    private <R> void runWork(IdempotentRequest request, Class<R> resultType) {
        when(commandIdempotency.call(eq(request.operation()), eq(request.idempotencyKey()), eq(request.request()),
                eq(resultType), any()))
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());
    }

    /**
     * Makes the open-challenge lookup for {@code TOKEN}'s hash, as a {@code purpose} token at {@code NOW}, find
     * {@code challenge}, or nothing when it is {@code null}.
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
