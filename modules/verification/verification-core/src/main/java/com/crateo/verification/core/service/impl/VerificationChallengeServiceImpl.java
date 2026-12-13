package com.crateo.verification.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.verification.api.VerificationApiConstants.DETAIL_TOKEN_INVALID;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_COMMAND_IDEMPOTENCY;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.util.Sha256;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.CheckChallengeResult;
import com.crateo.verification.api.dto.result.StartChallengeResult;
import com.crateo.verification.core.config.VerificationProperties;
import com.crateo.verification.core.config.VerificationTransactional;
import com.crateo.verification.core.entity.VerificationChallenge;
import com.crateo.verification.core.model.ChallengeIssue;
import com.crateo.verification.core.model.ChallengeUse;
import com.crateo.verification.core.model.IdempotentRequest;
import com.crateo.verification.core.model.OpenChallenge;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import com.crateo.verification.core.service.VerificationChallengeService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * The {@code VerificationChallengeService} implementation; its behaviour, constraints and method documentation live on
 * the interface.
 */
@Service
public class VerificationChallengeServiceImpl implements VerificationChallengeService {

    private static final Logger log = LoggerFactory.getLogger(VerificationChallengeServiceImpl.class);

    private final Clock clock;
    private final Duration emailVerificationTtl;
    private final Duration passwordResetTtl;
    private final Duration inviteTtl;
    private final CommandIdempotency commandIdempotency;
    private final VerificationChallengeRepo verificationChallengeRepo;

    /**
     * Creates the service.
     *
     * @param clock                     the clock that stamps each challenge and decides what has expired
     * @param properties                the verification settings, for how long each kind of link works
     * @param verificationChallengeRepo the challenge rows
     * @param commandIdempotency        the verification module's command idempotency
     */
    public VerificationChallengeServiceImpl(
            Clock clock,
            VerificationProperties properties,
            VerificationChallengeRepo verificationChallengeRepo,
            @Qualifier(VERIFICATION_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency
    ) {
        this.clock = clock;
        this.emailVerificationTtl = properties.emailVerification().ttl();
        this.passwordResetTtl = properties.passwordReset().ttl();
        this.inviteTtl = properties.invite().ttl();
        this.commandIdempotency = commandIdempotency;
        this.verificationChallengeRepo = verificationChallengeRepo;
    }

    @Override
    @VerificationTransactional
    public StartChallengeResult issueChallenge(ChallengeIssue issue) {
        return callOnce(issue.idempotentRequest(), StartChallengeResult.class,
                () -> new StartChallengeResult(issue.challengeId(), store(issue)));
    }

    @Override
    @VerificationTransactional
    public UUID useChallenge(ChallengeUse use) {
        if (!use.runIdempotently()) {
            return consume(use);
        }
        return callOnce(Objects.requireNonNull(use.idempotentRequest()), UUID.class, () -> consume(use));
    }

    @Override
    @VerificationTransactional(readOnly = true)
    public CheckChallengeResult check(TokenCheckQuery query) {
        return verificationChallengeRepo
                .findOpen(clock.instant(), query.purpose().name(), Sha256.digest(query.token()))
                .map(challenge -> CheckChallengeResult.accepted(challenge.subjectId(), challenge.expiresAt()))
                .orElseGet(CheckChallengeResult::refused);
    }

    /**
     * Runs {@code work} once per {@code request}'s operation and key with {@code CommandIdempotency.call}.
     *
     * @param request    the command's operation, key and request
     * @param resultType the result's class, to read a stored result back
     * @param work       the command's work
     * @param <R>        the result type
     * @return the first call's result
     */
    private <R> R callOnce(IdempotentRequest request, Class<R> resultType, Supplier<R> work) {
        return commandIdempotency.call(request.operation(), request.idempotencyKey(), request.request(), resultType,
                work);
    }

    /**
     * Closes the subject's open challenges for {@code issue}'s purpose as replaced, then stores {@code issue}'s
     * challenge, expiring after that purpose's TTL.
     *
     * @param issue the challenge to store
     * @return when the new challenge expires
     */
    private Instant store(ChallengeIssue issue) {
        Duration ttl = switch (issue.purpose()) {
            case EMAIL_VERIFICATION -> emailVerificationTtl;
            case PASSWORD_RESET -> passwordResetTtl;
            case INVITE -> inviteTtl;
        };
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        int replaced = verificationChallengeRepo.revokeOpen(now, issue.subjectId(), issue.purpose().name());
        verificationChallengeRepo.save(new VerificationChallenge(issue.challengeId(), now, issue.subjectId(),
                expiresAt, issue.tokenHash(), issue.purpose()));
        log.info("Issued challenge {} ({}) for {}, replacing {} open", issue.challengeId(), issue.purpose(),
                issue.subjectId(), replaced);
        return expiresAt;
    }

    /**
     * Looks up the open, unexpired challenge for {@code use}'s purpose by its token's hash, then marks it used with a
     * conditional update by its ID, so of two concurrent calls with the same token only one succeeds.
     *
     * @param use the token and its purpose
     * @return the user or invite the token was issued for
     * @throws CrateoException with {@code VERIFICATION_TOKEN_INVALID} when no open challenge matches, or a concurrent
     *                         call used it first
     */
    private UUID consume(ChallengeUse use) {
        Instant now = clock.instant();
        OpenChallenge challenge = verificationChallengeRepo
                .findOpen(now, use.purpose().name(), Sha256.digest(use.token()))
                .orElseThrow(VerificationChallengeServiceImpl::tokenInvalid);
        if (verificationChallengeRepo.consume(now, challenge.id()) == NO_ROWS_CHANGED) {
            throw tokenInvalid();
        }
        log.info("Used {} challenge {} of {}", use.purpose(), challenge.id(), challenge.subjectId());
        return challenge.subjectId();
    }

    /**
     * Builds the error for a token that cannot be used: unknown, expired, already used or replaced, or used by a
     * concurrent call between {@code findOpen} and {@code consume}. One error for every case, so a caller learns
     * nothing about which tokens exist.
     *
     * @return a {@code CrateoException} with {@code VERIFICATION_TOKEN_INVALID}
     */
    private static CrateoException tokenInvalid() {
        return new CrateoException(VerificationErrorCode.TOKEN_INVALID, DETAIL_TOKEN_INVALID);
    }
}
