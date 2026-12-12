package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Sends a new verification link in the background, on the resend pool, so the request that asked for it answers in
 * the same time whether or not an email goes out: its timing never tells whether an account exists. When the pool is
 * full the send is dropped, and the user can ask again once the cooldown ends.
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
        try {
            verificationApi.startEmailVerification(new StartEmailVerificationCommand(IdempotencyKey.of(Ids.newId()),
                    userId, email, firstName));
        } catch (RuntimeException e) {
            log.warn("Could not send a new verification link to user {}", userId, e);
        }
    }
}
