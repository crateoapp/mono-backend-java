package com.crateo.verification.core.service.impl;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_VERIFICATION_URL;
import static com.crateo.verification.core.constant.ChallengeConstants.VERIFICATION_URL_FORMAT;

import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.dto.command.SendEmailCommand;
import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.util.Sha256;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.result.StartEmailVerificationResult;
import com.crateo.verification.core.component.VerificationTokens;
import com.crateo.verification.core.config.VerificationProperties;
import com.crateo.verification.core.service.EmailVerificationService;
import com.crateo.verification.core.service.VerificationChallengeService;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code EmailVerificationService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationServiceImpl.class);

    private final String linkBaseUrl;
    private final NotificationApi notificationApi;
    private final VerificationTokens verificationTokens;
    private final VerificationChallengeService verificationChallengeService;

    /**
     * Creates the service.
     *
     * @param properties                   the verification settings, for the link's page
     * @param notificationApi              NotificationModule's port, which queues the email
     * @param verificationTokens           generates tokens
     * @param verificationChallengeService stores the challenge
     */
    public EmailVerificationServiceImpl(
            VerificationProperties properties,
            NotificationApi notificationApi,
            VerificationTokens verificationTokens,
            VerificationChallengeService verificationChallengeService
    ) {
        this.linkBaseUrl = properties.emailVerification().url();
        this.notificationApi = notificationApi;
        this.verificationTokens = verificationTokens;
        this.verificationChallengeService = verificationChallengeService;
    }

    @Override
    public StartEmailVerificationResult start(StartEmailVerificationCommand command) {
        UUID challengeId = Ids.newId();
        String token = verificationTokens.generate();
        StartEmailVerificationResult result = TenantContext.callAsSystem(() ->
                verificationChallengeService.issueEmailVerification(challengeId, command, Sha256.digest(token)));
        if (!result.challengeId().equals(challengeId)) {
            log.info("Email verification {} was already started for user {}; its email is not sent again",
                    result.challengeId(), command.userId());
            return result;
        }
        String link = String.format(VERIFICATION_URL_FORMAT, linkBaseUrl, token);
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, command.firstName(), PARAM_VERIFICATION_URL, link);
        notificationApi.sendEmail(new SendEmailCommand(new IdempotencyKey(challengeId.toString()),
                EmailTemplate.EMAIL_VERIFICATION, command.email(), params));
        log.info("Queued the verification email of challenge {} for user {}", challengeId, command.userId());
        return result;
    }
}
