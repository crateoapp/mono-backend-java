package com.crateo.verification.api;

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
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.NonNull;

/**
 * VerificationModule's port for other modules: one-time tokens that prove something about a user, sent as links by
 * NotificationModule. Only a token's SHA-256 is stored; the token itself exists only in the link. Treat every call as
 * remote: today a local adapter answers it in this process, after a split an HTTP client does. Tokens belong to users,
 * not businesses, so the caller holds no {@code TenantContext} scope for a business when it calls; and it calls a
 * {@code start} method after its own transaction commits, so the email never names a user that was rolled back.
 */
public interface VerificationApi {

    /**
     * Issues a new email-verification token for {@code command.userId()}, valid for
     * {@code crateo.verification.email-verification.ttl} (24 hours by default), and emails its link to
     * {@code command.email()}. Every earlier open token of the user for this purpose stops working, so only the newest
     * link verifies. The token is stored in VerificationModule's transaction; the email is queued with
     * NotificationModule only after that commits, so a rolled-back token is never sent.
     *
     * <p>Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first result and sends
     * nothing more. The token is not kept, so a repeat cannot resend it either: if queueing the email failed, start
     * again with a new key, which issues a new link.
     *
     * @param command who to verify and where to send the link
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    StartChallengeResult startEmailVerification(@NotNull @Valid StartEmailVerificationCommand command);

    /**
     * Does everything {@code startEmailVerification} does, with the same rules, but the email also tells the user that
     * someone just tried to sign up with their address, which already has an account, before asking them to verify
     * it. For a sign-up with the email of an account not yet verified.
     *
     * @param command who to verify and where to send the link
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    StartChallengeResult startAccountExistsVerification(@NotNull @Valid StartEmailVerificationCommand command);

    /**
     * Uses an email-verification token: accepted once, while it has not expired and no newer token replaced it. The
     * check and the use are one conditional update, so two concurrent calls with the same token never both succeed.
     *
     * <p>Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first result, even though
     * the token is now used.
     *
     * @param command the token and the command's key
     * @return the user whose email address is now verified
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code VERIFICATION_TOKEN_INVALID} when the
     *                                                             token is unknown, expired, already used or
     *                                                             replaced; with {@code COMMON_IDEMPOTENCY_KEY_REUSED}
     *                                                             when the key was already used for a different
     *                                                             command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    VerifyEmailResult verifyEmail(@NotNull @Valid VerifyEmailCommand command);

    /**
     * Issues a new password-reset token for {@code command.userId()}, valid for
     * {@code crateo.verification.password-reset.ttl} (15 minutes by default), and emails its link to
     * {@code command.email()}. Every earlier open reset token of the user stops working, so only the newest link
     * works. As with {@code startEmailVerification}, the token is stored first and the email queued only after that
     * commits.
     *
     * <p>Idempotent: a repeat with the same {@code idempotencyKey} and command returns the first result and sends
     * nothing more; start again with a new key to send a new link.
     *
     * @param command who asked and where to send the link
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    StartChallengeResult startPasswordReset(@NotNull @Valid StartPasswordResetCommand command);

    /**
     * Uses a password-reset token: accepted once, while it has not expired and no newer reset token replaced it. The
     * check and the use are one conditional update, so two concurrent calls with the same token never both succeed.
     *
     * <p>Not idempotent, on purpose: the result lets the caller change the password, so a used token is refused every
     * time, even to a retry after a lost response. Change the password only after this returns, and treat an error
     * as "no change allowed".
     *
     * @param command the token
     * @return the user who may now set a new password
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code VERIFICATION_TOKEN_INVALID} when the
     *                                                             token is unknown, expired, already used or replaced
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    UsePasswordResetResult usePasswordReset(@NotNull @Valid UsePasswordResetCommand command);

    /**
     * Issues an invite token for {@code command.inviteId()}, valid for {@code crateo.verification.invite.ttl} (7 days
     * by default), and emails its link to {@code command.email()}. Earlier open tokens of the same invite stop working.
     * Stored first, emailed after commit, and idempotent per key, as with {@code startPasswordReset}.
     *
     * @param command the invite, where to send the link, and the names the email shows
     * @return the stored challenge and when its link expires
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the
     *                                                             key was already used for a different command
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    StartChallengeResult startInvite(@NotNull @Valid StartInviteCommand command);

    /**
     * Uses an invite token once, like {@code usePasswordReset}: not idempotent, so a used link is refused every time.
     *
     * @param command the token
     * @return the invite that may now be accepted
     * @throws ConstraintViolationException when {@code command} is null or invalid
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code VERIFICATION_TOKEN_INVALID} when the
     *                                                             token is unknown, expired, already used or replaced
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    UseInviteResult useInvite(@NotNull @Valid UseInviteCommand command);

    /**
     * Tells whether {@code query.token()} would be accepted now for {@code query.purpose()}, without using it, e.g.
     * so a page shows its form only for a live link. Changes nothing. The answer can change before the token is used
     * (it expires, or another tab uses it), so the command that uses it checks again.
     *
     * @param query the token and the purpose it must have been issued for
     * @return valid with its expiry, or not valid for any reason
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    TokenCheckResult checkToken(@NotNull @Valid TokenCheckQuery query);

    /**
     * Does what {@code checkToken} does for an invite token, and also returns the invite it would accept, so the
     * caller can show the right form before the token is used with {@code useInvite}.
     *
     * @param query the token
     * @return valid with the invite and its expiry, or not valid for any reason
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws IllegalStateException when the caller holds a {@code TenantContext} scope for a business
     */
    @NonNull
    InviteCheckResult checkInvite(@NotNull @Valid InviteCheckQuery query);
}
