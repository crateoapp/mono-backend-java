package com.crateo.verification.core.adapter;

import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_MODE_PROPERTY;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.VerifyEmailCommand;
import com.crateo.verification.api.dto.query.TokenCheckQuery;
import com.crateo.verification.api.dto.result.StartEmailVerificationResult;
import com.crateo.verification.api.dto.result.TokenCheckResult;
import com.crateo.verification.api.dto.result.VerifyEmailResult;
import com.crateo.verification.core.service.EmailVerificationService;
import com.crateo.verification.core.service.VerificationChallengeService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code VerificationApi}, active while {@code crateo.modules.verification.mode} is {@code local} (the
 * default). Tokens belong to users, not businesses, so it runs the challenge work in the system scope.
 * {@code startEmailVerification} and {@code startAccountExistsVerification}, which differ only in the email's template,
 * leave that to {@code EmailVerificationService}, which keeps the scope to its own
 * database work and calls NotificationModule outside it, as a remote caller would.
 *
 * <p>{@code @Validated}: the constraints declared on {@code VerificationApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = VERIFICATION_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalVerificationApi implements VerificationApi {

    private final EmailVerificationService emailVerificationService;
    private final VerificationChallengeService verificationChallengeService;

    /**
     * Creates the adapter.
     *
     * @param emailVerificationService     starts email verification
     * @param verificationChallengeService uses and checks tokens
     */
    public LocalVerificationApi(
            EmailVerificationService emailVerificationService,
            VerificationChallengeService verificationChallengeService
    ) {
        this.emailVerificationService = emailVerificationService;
        this.verificationChallengeService = verificationChallengeService;
    }

    @Override
    public StartEmailVerificationResult startEmailVerification(StartEmailVerificationCommand command) {
        return emailVerificationService.start(command, EmailTemplate.EMAIL_VERIFICATION);
    }

    @Override
    public StartEmailVerificationResult startAccountExistsVerification(StartEmailVerificationCommand command) {
        return emailVerificationService.start(command, EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS);
    }

    @Override
    public VerifyEmailResult verifyEmail(VerifyEmailCommand command) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.verifyEmail(command));
    }

    @Override
    public TokenCheckResult checkToken(TokenCheckQuery query) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.check(query));
    }
}
