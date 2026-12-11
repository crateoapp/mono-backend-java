package com.crateo.verification.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.verification.core.constant.ChallengeConstants.DETAIL_TOKEN_INVALID;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_EMAIL_VERIFICATION;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_VERIFY_EMAIL;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_COMMAND_IDEMPOTENCY;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.util.Sha256;
import com.crateo.verification.api.VerificationErrorCode;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.StartEmailVerificationResult;
import com.crateo.verification.api.dto.result.TokenCheckResult;
import com.crateo.verification.api.dto.result.VerifyEmailResult;
import com.crateo.verification.api.enums.VerificationPurpose;
import com.crateo.verification.core.config.VerificationProperties;
import com.crateo.verification.core.config.VerificationTransactional;
import com.crateo.verification.core.entity.VerificationChallenge;
import com.crateo.verification.core.model.OpenChallenge;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import com.crateo.verification.core.service.VerificationChallengeService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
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
    private final CommandIdempotency commandIdempotency;
    private final VerificationChallengeRepo verificationChallengeRepo;

    /**
     * Creates the service.
     *
     * @param clock                     the clock that stamps each challenge and decides what has expired
     * @param properties                the verification settings, for how long a link works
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
        this.commandIdempotency = commandIdempotency;
        this.verificationChallengeRepo = verificationChallengeRepo;
    }

    @Override
    @VerificationTransactional
    public StartEmailVerificationResult issueEmailVerification(
            UUID challengeId,
            StartEmailVerificationCommand command,
            byte[] tokenHash
    ) {
        return commandIdempotency.call(OPERATION_START_EMAIL_VERIFICATION, command.idempotencyKey(), command,
                StartEmailVerificationResult.class, () -> {
                    Instant now = clock.instant();
                    Instant expiresAt = now.plus(emailVerificationTtl);
                    int replaced = verificationChallengeRepo.revokeOpen(now, command.userId(),
                            VerificationPurpose.EMAIL_VERIFICATION.name());
                    verificationChallengeRepo.save(new VerificationChallenge(challengeId, now, command.userId(),
                            expiresAt, tokenHash, VerificationPurpose.EMAIL_VERIFICATION));
                    log.info("Issued challenge {} ({}) for user {}, replacing {} open", challengeId,
                            VerificationPurpose.EMAIL_VERIFICATION, command.userId(), replaced);
                    return new StartEmailVerificationResult(challengeId, expiresAt);
                });
    }

    @Override
    @VerificationTransactional
    public VerifyEmailResult verifyEmail(VerifyEmailCommand command) {
        return commandIdempotency.call(OPERATION_VERIFY_EMAIL, command.idempotencyKey(), command,
                VerifyEmailResult.class, () -> {
                    Instant now = clock.instant();
                    OpenChallenge challenge = verificationChallengeRepo
                            .findOpen(now, VerificationPurpose.EMAIL_VERIFICATION.name(),
                                    Sha256.digest(command.token()))
                            .orElseThrow(VerificationChallengeServiceImpl::tokenInvalid);
                    if (verificationChallengeRepo.consume(now, challenge.id()) == NO_ROWS_CHANGED) {
                        throw tokenInvalid();
                    }
                    log.info("Verified the email address of user {} with challenge {}", challenge.userId(),
                            challenge.id());
                    return new VerifyEmailResult(challenge.userId());
                });
    }

    @Override
    @VerificationTransactional(readOnly = true)
    public TokenCheckResult check(TokenCheckQuery query) {
        return verificationChallengeRepo
                .findOpen(clock.instant(), query.purpose().name(), Sha256.digest(query.token()))
                .map(challenge -> TokenCheckResult.accepted(challenge.expiresAt()))
                .orElseGet(TokenCheckResult::refused);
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
