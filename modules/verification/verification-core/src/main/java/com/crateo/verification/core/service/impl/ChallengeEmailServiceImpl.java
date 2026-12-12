package com.crateo.verification.core.service.impl;

import static com.crateo.notification.api.NotificationApiConstants.PARAM_FIRST_NAME;
import static com.crateo.notification.api.NotificationApiConstants.PARAM_RESET_URL;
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
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.api.dto.result.StartEmailVerificationResult;
import com.crateo.verification.api.dto.result.StartPasswordResetResult;
import com.crateo.verification.core.component.VerificationTokens;
import com.crateo.verification.core.config.VerificationProperties;
import com.crateo.verification.core.model.LinkEmail;
import com.crateo.verification.core.service.ChallengeEmailService;
import com.crateo.verification.core.service.VerificationChallengeService;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code ChallengeEmailService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class ChallengeEmailServiceImpl implements ChallengeEmailService {

    private static final Logger log = LoggerFactory.getLogger(ChallengeEmailServiceImpl.class);

    private final String emailVerificationUrl;
    private final String passwordResetUrl;
    private final NotificationApi notificationApi;
    private final VerificationTokens verificationTokens;
    private final VerificationChallengeService verificationChallengeService;

    /**
     * Creates the service.
     *
     * @param properties                   the verification settings, for each link's page
     * @param notificationApi              NotificationModule's port, which queues the email
     * @param verificationTokens           generates tokens
     * @param verificationChallengeService stores the challenge
     */
    public ChallengeEmailServiceImpl(
            VerificationProperties properties,
            NotificationApi notificationApi,
            VerificationTokens verificationTokens,
            VerificationChallengeService verificationChallengeService
    ) {
        this.emailVerificationUrl = properties.emailVerification().url();
        this.passwordResetUrl = properties.passwordReset().url();
        this.notificationApi = notificationApi;
        this.verificationTokens = verificationTokens;
        this.verificationChallengeService = verificationChallengeService;
    }

    @Override
    public StartEmailVerificationResult startEmailVerification(
            StartEmailVerificationCommand command,
            EmailTemplate template
    ) {
        return start(command.userId(), command.email(), command.firstName(),
                new LinkEmail(template, PARAM_VERIFICATION_URL, emailVerificationUrl),
                StartEmailVerificationResult::challengeId,
                (challengeId, tokenHash) ->
                        verificationChallengeService.issueEmailVerification(challengeId, command, tokenHash));
    }

    @Override
    public StartPasswordResetResult startPasswordReset(StartPasswordResetCommand command) {
        return start(command.userId(), command.email(), command.firstName(),
                new LinkEmail(EmailTemplate.PASSWORD_RESET, PARAM_RESET_URL, passwordResetUrl),
                StartPasswordResetResult::challengeId,
                (challengeId, tokenHash) ->
                        verificationChallengeService.issuePasswordReset(challengeId, command, tokenHash));
    }

    /**
     * Generates a token and a challenge ID, then stores the challenge with {@code issue} in the system scope. When the
     * stored challenge is not the one just generated, the command is a repeat whose token was never kept, so nothing is
     * sent; otherwise it queues {@code linkEmail}'s email to {@code email}, keyed by the challenge ID, with
     * {@code firstName} and the link: {@code linkEmail.baseUrl()} plus {@code #token=<token>}.
     *
     * @param userId        the user the challenge is for, for the log
     * @param email         where to send the link
     * @param firstName     the user's first name, for the greeting
     * @param linkEmail     the template, its link parameter and the link's page
     * @param challengeIdOf reads the stored challenge's ID from the result
     * @param issue         stores the challenge from its ID and token hash, and returns the stored result
     * @param <R>           the result type
     * @return the stored challenge: this call's, or the first call's on a repeat
     */
    private <R> R start(
            UUID userId,
            String email,
            String firstName,
            LinkEmail linkEmail,
            Function<R, UUID> challengeIdOf,
            BiFunction<UUID, byte[], R> issue
    ) {
        UUID challengeId = Ids.newId();
        String token = verificationTokens.generate();
        R result = TenantContext.callAsSystem(() -> issue.apply(challengeId, Sha256.digest(token)));
        UUID storedChallengeId = challengeIdOf.apply(result);
        if (!storedChallengeId.equals(challengeId)) {
            log.info("Challenge {} was already started for user {}; its {} email is not sent again",
                    storedChallengeId, userId, linkEmail.template());
            return result;
        }
        String link = String.format(VERIFICATION_URL_FORMAT, linkEmail.baseUrl(), token);
        Map<String, String> params = Map.of(PARAM_FIRST_NAME, firstName, linkEmail.urlParam(), link);
        notificationApi.sendEmail(new SendEmailCommand(new IdempotencyKey(challengeId.toString()),
                linkEmail.template(), email, params));
        log.info("Queued the {} email of challenge {} for user {}", linkEmail.template(), challengeId, userId);
        return result;
    }
}
