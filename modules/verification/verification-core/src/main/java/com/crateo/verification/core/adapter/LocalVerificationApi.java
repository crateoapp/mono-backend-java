package com.crateo.verification.core.adapter;

import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_MODE_PROPERTY;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.verification.api.VerificationApi;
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
import com.crateo.verification.core.service.ChallengeEmailService;
import com.crateo.verification.core.service.VerificationChallengeService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code VerificationApi}, active while {@code crateo.modules.verification.mode} is {@code local} (the
 * default). Tokens belong to users, not businesses, so it runs the challenge work in the system scope. The
 * {@code start} methods leave that to {@code ChallengeEmailService}, which keeps the scope to its own database work and
 * calls NotificationModule outside it, as a remote caller would; {@code startEmailVerification} and
 * {@code startAccountExistsVerification} differ only in the email's template.
 *
 * <p>{@code @Validated}: the constraints declared on {@code VerificationApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = VERIFICATION_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalVerificationApi implements VerificationApi {

    private final ChallengeEmailService challengeEmailService;
    private final VerificationChallengeService verificationChallengeService;

    /**
     * Creates the adapter.
     *
     * @param challengeEmailService        starts challenges whose link is emailed
     * @param verificationChallengeService uses and checks tokens
     */
    public LocalVerificationApi(
            ChallengeEmailService challengeEmailService,
            VerificationChallengeService verificationChallengeService
    ) {
        this.challengeEmailService = challengeEmailService;
        this.verificationChallengeService = verificationChallengeService;
    }

    @Override
    public StartChallengeResult startEmailVerification(StartEmailVerificationCommand command) {
        return challengeEmailService.startEmailVerification(command, EmailTemplate.EMAIL_VERIFICATION);
    }

    @Override
    public StartChallengeResult startAccountExistsVerification(StartEmailVerificationCommand command) {
        return challengeEmailService.startEmailVerification(command, EmailTemplate.EMAIL_VERIFICATION_ACCOUNT_EXISTS);
    }

    @Override
    public StartChallengeResult startPasswordReset(StartPasswordResetCommand command) {
        return challengeEmailService.startPasswordReset(command);
    }

    @Override
    public UsePasswordResetResult usePasswordReset(UsePasswordResetCommand command) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.usePasswordReset(command));
    }

    @Override
    public StartChallengeResult startInvite(StartInviteCommand command) {
        return challengeEmailService.startInvite(command);
    }

    @Override
    public UseInviteResult useInvite(UseInviteCommand command) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.useInvite(command));
    }

    @Override
    public VerifyEmailResult verifyEmail(VerifyEmailCommand command) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.verifyEmail(command));
    }

    @Override
    public TokenCheckResult checkToken(TokenCheckQuery query) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.check(query));
    }

    @Override
    public InviteCheckResult checkInvite(InviteCheckQuery query) {
        return TenantContext.callAsSystem(() -> verificationChallengeService.checkInvite(query));
    }
}
