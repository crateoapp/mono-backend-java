package com.crateo.verification.core.service;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.api.dto.result.StartChallengeResult;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Starts a challenge whose link is emailed: stores the challenge, then has NotificationModule email the link. The two
 * steps are separate local transactions in two modules, run in that order, so an email never carries a token that was
 * rolled back. Must not be called inside a {@code @VerificationTransactional} transaction: the challenge would join it
 * and commit only after the email was queued.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface ChallengeEmailService {

    /**
     * Generates a token and a challenge ID, then in the system scope stores the challenge through
     * {@code VerificationChallengeService.issueEmailVerification}, which commits before this returns. On a first call
     * it then queues the {@code template} email with {@code NotificationApi.sendEmail}, keyed by the challenge ID,
     * with the user's first name and the link {@code crateo.verification.email-verification.url} plus
     * {@code #token=<token>}. On a repeat of {@code command} it sends nothing, since the first token was never kept.
     *
     * @param command  who to verify and where to send the link
     * @param template the email to send: a verification template, whose parameters are {@code PARAM_FIRST_NAME} and
     *                 {@code PARAM_VERIFICATION_URL}
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when an argument is null or {@code command} is invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when the caller holds a {@code TenantContext} scope for a business
     */
    StartChallengeResult startEmailVerification(
            @NotNull @Valid StartEmailVerificationCommand command,
            @NotNull EmailTemplate template
    );

    /**
     * Does what {@code startEmailVerification} does, with the same rules, for a password reset: stores the challenge
     * through {@code VerificationChallengeService.issuePasswordReset}, then on a first call queues the
     * {@code PASSWORD_RESET} email with the link {@code crateo.verification.password-reset.url} plus
     * {@code #token=<token>}.
     *
     * @param command who asked and where to send the link
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when the caller holds a {@code TenantContext} scope for a business
     */
    StartChallengeResult startPasswordReset(@NotNull @Valid StartPasswordResetCommand command);

    /**
     * Does what {@code startEmailVerification} does, with the same rules, for an invite: stores the challenge through
     * {@code VerificationChallengeService.issueInvite}, then on a first call queues the {@code INVITE} email with the
     * inviter's and business's names and the link {@code crateo.verification.invite.url} plus {@code #token=<token>}.
     *
     * @param command the invite and where to send the link
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws CrateoException              with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the key was already used for
     *                                      a different command
     * @throws IllegalStateException        when the caller holds a {@code TenantContext} scope for a business
     */
    StartChallengeResult startInvite(@NotNull @Valid StartInviteCommand command);
}
