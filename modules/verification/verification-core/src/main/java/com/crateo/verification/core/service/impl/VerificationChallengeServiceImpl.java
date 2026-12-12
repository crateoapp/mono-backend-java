package com.crateo.verification.core.service.impl;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.verification.core.constant.ChallengeConstants.DETAIL_TOKEN_INVALID;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_EMAIL_VERIFICATION;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_INVITE;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_START_PASSWORD_RESET;
import static com.crateo.verification.core.constant.ChallengeConstants.OPERATION_VERIFY_EMAIL;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_COMMAND_IDEMPOTENCY;

import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.util.Sha256;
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
    public StartChallengeResult issueEmailVerification(
            UUID challengeId,
            StartEmailVerificationCommand command,
            byte[] tokenHash
    ) {
        return commandIdempotency.call(OPERATION_START_EMAIL_VERIFICATION, command.idempotencyKey(), command,
                StartChallengeResult.class, () -> new StartChallengeResult(challengeId,
                        store(emailVerificationTtl, command.userId(), tokenHash, challengeId,
                                VerificationPurpose.EMAIL_VERIFICATION)));
    }

    @Override
    @VerificationTransactional
    public StartChallengeResult issuePasswordReset(
            UUID challengeId,
            StartPasswordResetCommand command,
            byte[] tokenHash
    ) {
        return commandIdempotency.call(OPERATION_START_PASSWORD_RESET, command.idempotencyKey(), command,
                StartChallengeResult.class, () -> new StartChallengeResult(challengeId,
                        store(passwordResetTtl, command.userId(), tokenHash, challengeId,
                                VerificationPurpose.PASSWORD_RESET)));
    }

    @Override
    @VerificationTransactional
    public StartChallengeResult issueInvite(UUID challengeId, StartInviteCommand command, byte[] tokenHash) {
        return commandIdempotency.call(OPERATION_START_INVITE, command.idempotencyKey(), command,
                StartChallengeResult.class, () -> new StartChallengeResult(challengeId,
                        store(inviteTtl, command.inviteId(), tokenHash, challengeId, VerificationPurpose.INVITE)));
    }

    @Override
    @VerificationTransactional
    public VerifyEmailResult verifyEmail(VerifyEmailCommand command) {
        return commandIdempotency.call(OPERATION_VERIFY_EMAIL, command.idempotencyKey(), command,
                VerifyEmailResult.class, () -> {
                    OpenChallenge challenge = consumeOpen(VerificationPurpose.EMAIL_VERIFICATION, command.token());
                    log.info("Verified the email address of user {} with challenge {}", challenge.subjectId(),
                            challenge.id());
                    return new VerifyEmailResult(challenge.subjectId());
                });
    }

    @Override
    @VerificationTransactional
    public UsePasswordResetResult usePasswordReset(UsePasswordResetCommand command) {
        OpenChallenge challenge = consumeOpen(VerificationPurpose.PASSWORD_RESET, command.token());
        log.info("Used password-reset challenge {} of user {}", challenge.id(), challenge.subjectId());
        return new UsePasswordResetResult(challenge.subjectId());
    }

    @Override
    @VerificationTransactional
    public UseInviteResult useInvite(UseInviteCommand command) {
        OpenChallenge challenge = consumeOpen(VerificationPurpose.INVITE, command.token());
        log.info("Used invite challenge {} of invite {}", challenge.id(), challenge.subjectId());
        return new UseInviteResult(challenge.subjectId());
    }

    @Override
    @VerificationTransactional(readOnly = true)
    public TokenCheckResult check(TokenCheckQuery query) {
        return verificationChallengeRepo
                .findOpen(clock.instant(), query.purpose().name(), Sha256.digest(query.token()))
                .map(challenge -> TokenCheckResult.accepted(challenge.expiresAt()))
                .orElseGet(TokenCheckResult::refused);
    }

    @Override
    @VerificationTransactional(readOnly = true)
    public InviteCheckResult checkInvite(InviteCheckQuery query) {
        return verificationChallengeRepo
                .findOpen(clock.instant(), VerificationPurpose.INVITE.name(), Sha256.digest(query.token()))
                .map(challenge -> InviteCheckResult.accepted(challenge.subjectId(), challenge.expiresAt()))
                .orElseGet(InviteCheckResult::refused);
    }

    /**
     * Closes {@code subjectId}'s open challenges for {@code purpose} as replaced, then stores challenge
     * {@code challengeId} with {@code tokenHash}, expiring {@code ttl} from now.
     *
     * @param ttl         how long the new challenge's link works
     * @param subjectId   who the challenge is for: a user, or an invite
     * @param tokenHash   the SHA-256 of the token the caller will send
     * @param challengeId the new challenge's ID
     * @param purpose     what the token proves
     * @return when the new challenge expires
     */
    private Instant store(
            Duration ttl,
            UUID subjectId,
            byte[] tokenHash,
            UUID challengeId,
            VerificationPurpose purpose
    ) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        int replaced = verificationChallengeRepo.revokeOpen(now, subjectId, purpose.name());
        verificationChallengeRepo.save(new VerificationChallenge(challengeId, now, subjectId, expiresAt, tokenHash,
                purpose));
        log.info("Issued challenge {} ({}) for {}, replacing {} open", challengeId, purpose, subjectId, replaced);
        return expiresAt;
    }

    /**
     * Looks up the open, unexpired {@code purpose} challenge by {@code token}'s hash, then marks it used with a
     * conditional update by its ID that changes it only if it is still open, so of two concurrent calls with the same
     * token only one succeeds.
     *
     * @param purpose what the token must have been issued for
     * @param token   the token from the link
     * @return the challenge just used
     * @throws CrateoException with {@code VERIFICATION_TOKEN_INVALID} when no open challenge matches, or a concurrent
     *                         call used it first
     */
    private OpenChallenge consumeOpen(VerificationPurpose purpose, String token) {
        Instant now = clock.instant();
        OpenChallenge challenge = verificationChallengeRepo.findOpen(now, purpose.name(), Sha256.digest(token))
                .orElseThrow(VerificationChallengeServiceImpl::tokenInvalid);
        if (verificationChallengeRepo.consume(now, challenge.id()) == NO_ROWS_CHANGED) {
            throw tokenInvalid();
        }
        return challenge;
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
