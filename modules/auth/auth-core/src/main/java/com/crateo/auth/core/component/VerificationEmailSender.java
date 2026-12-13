package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Sends a new email-verification, password-reset or invite link in the background, on the resend pool, so the request
 * that asked for it answers in the same time whether or not an email goes out: its timing never tells whether an
 * account exists. The pool's threads hold no {@code TenantContext} scope, which {@code VerificationApi} requires. When
 * the pool is full the send is dropped, and the user can ask again.
 */
@Component
@Validated
public class VerificationEmailSender {

    private static final Logger log = LoggerFactory.getLogger(VerificationEmailSender.class);

    private final VerificationApi verificationApi;

    /**
     * Creates the sender.
     *
     * @param verificationApi issues the link and queues its email
     */
    public VerificationEmailSender(VerificationApi verificationApi) {
        this.verificationApi = verificationApi;
    }

    /**
     * Has VerificationModule issue {@code userId} a new link and email it to {@code email}, under a new idempotency
     * key, so earlier links stop working. Runs with no {@code TenantContext} scope, on the resend pool. A failure is
     * logged, not thrown: nobody waits for the result, and the user can ask again.
     *
     * @param userId    the unverified user
     * @param email     the normalised address
     * @param firstName the first name the email greets
     */
    @Async(AUTH_RESEND_EXECUTOR)
    public void send(@NotNull UUID userId, @NotBlank String email, @NotBlank String firstName) {
        start(verificationApi::startEmailVerification, verification(userId, email, firstName), userId);
    }

    /**
     * Like {@code send}, but the email also tells the user someone just tried to sign up with their address, which
     * already has an account, before asking them to verify it.
     *
     * @param userId    the unverified user
     * @param email     the normalised address
     * @param firstName the first name the email greets
     */
    @Async(AUTH_RESEND_EXECUTOR)
    public void sendAccountExists(@NotNull UUID userId, @NotBlank String email, @NotBlank String firstName) {
        start(verificationApi::startAccountExistsVerification, verification(userId, email, firstName), userId);
    }

    /**
     * Like {@code send}, but the link resets the password instead of verifying the email. The user may be verified or
     * not. A new link replaces every earlier reset link of the user.
     *
     * @param userId    the user who asked
     * @param email     the normalised address
     * @param firstName the first name the email greets
     */
    @Async(AUTH_RESEND_EXECUTOR)
    public void sendPasswordReset(@NotNull UUID userId, @NotBlank String email, @NotBlank String firstName) {
        StartPasswordResetCommand command =
                new StartPasswordResetCommand(IdempotencyKey.of(Ids.newId()), userId, email, firstName);
        start(verificationApi::startPasswordReset, command, userId);
    }

    /**
     * Has VerificationModule issue a link for invite {@code inviteId} and email it to {@code email}, keyed by the
     * invite's ID, so a repeat for the same invite sends nothing more. Runs with no {@code TenantContext} scope, on
     * the resend pool, after the invite's transaction committed. A failure is logged, not thrown: inviting again
     * replaces the invite and sends a new link.
     *
     * @param inviteId     the invite the link accepts
     * @param email        the invitee's normalised address
     * @param inviterName  the inviting user's first name
     * @param businessName the business the invitee is asked to join
     */
    @Async(AUTH_RESEND_EXECUTOR)
    public void sendInvite(
            @NotNull UUID inviteId,
            @NotBlank String email,
            @NotBlank String inviterName,
            @NotBlank String businessName
    ) {
        StartInviteCommand command =
                new StartInviteCommand(IdempotencyKey.of(inviteId), inviteId, email, inviterName, businessName);
        start(verificationApi::startInvite, command, inviteId);
    }

    /**
     * Builds an email-verification command for {@code userId} under a new idempotency key.
     *
     * @param userId    the unverified user
     * @param email     the normalised address
     * @param firstName the first name the email greets
     * @return the command
     */
    private static StartEmailVerificationCommand verification(UUID userId, String email, String firstName) {
        return new StartEmailVerificationCommand(IdempotencyKey.of(Ids.newId()), userId, email, firstName);
    }

    /**
     * Calls {@code port} with {@code command}, and logs a failure instead of throwing it.
     *
     * @param port    the {@code VerificationApi} method that issues the link and queues its email
     * @param command   the command
     * @param subjectId the user, or for an invite the invite, the link is for, for the log
     * @param <C>       the command type
     */
    private static <C> void start(Consumer<C> port, C command, UUID subjectId) {
        try {
            port.accept(command);
        } catch (RuntimeException e) {
            log.warn("Could not send a new link for {}", subjectId, e);
        }
    }
}
