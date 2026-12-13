package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.AUTH_RESEND_EXECUTOR;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_SIGN_IN_URL;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Tells a verified user, in the background on the resend pool, that someone tried to sign up with their address or
 * asked to verify it, and links to sign-in. In the background, like {@code VerificationEmailSender}, so the request
 * answers in the same time whether or not an email goes out. When the pool is full the email is dropped.
 */
@Component
@Validated
public class AccountExistsEmailSender {

    private static final Logger log = LoggerFactory.getLogger(AccountExistsEmailSender.class);

    private final String signInUrl;
    private final NotificationApi notificationApi;

    /**
     * Creates the sender.
     *
     * @param properties      the auth settings, for the sign-in page
     * @param notificationApi queues the email
     */
    public AccountExistsEmailSender(AuthProperties properties, NotificationApi notificationApi) {
        this.signInUrl = properties.emailVerification().signInUrl();
        this.notificationApi = notificationApi;
    }

    /**
     * Has NotificationModule email {@code email} the {@code ACCOUNT_EXISTS} email, greeting {@code firstName} and
     * linking to {@code crateo.auth.email-verification.sign-in-url}, under a new idempotency key: the per-email
     * cooldown, not the key, limits how many go out. Runs with no {@code TenantContext} scope, on the resend pool. A
     * failure is logged, not thrown: nobody waits for the result.
     *
     * @param userId    the verified user, for the log
     * @param email     the normalised address
     * @param firstName the first name the email greets
     */
    @Async(AUTH_RESEND_EXECUTOR)
    public void send(@NotNull UUID userId, @NotBlank String email, @NotBlank String firstName) {
        try {
            notificationApi.sendEmail(new SendEmailCommand(IdempotencyKey.of(Ids.newId()), EmailTemplate.ACCOUNT_EXISTS,
                    email, Map.of(PARAM_FIRST_NAME, firstName, PARAM_SIGN_IN_URL, signInUrl)));
        } catch (RuntimeException e) {
            log.warn("Could not send the account-exists email to user {}", userId, e);
        }
    }
}
