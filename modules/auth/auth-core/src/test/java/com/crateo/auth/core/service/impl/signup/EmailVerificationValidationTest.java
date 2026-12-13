package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL;
import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL_SETTING;
import static com.crateo.auth.core.AuthTestFixtures.appUser;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.component.AccountExistsEmailSender;
import com.crateo.auth.core.component.RateLimitBuckets;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.impl.security.RateLimitServiceImpl;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.signup.VerificationResendService;
import com.crateo.auth.core.service.signup.VerifyEmailService;
import com.crateo.notification.api.NotificationApi;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.verification.api.VerificationApi;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code VerifyEmailService}, {@code VerificationResendService}, the resend methods of
 * {@code RateLimitService}, {@code VerificationEmailSender} and {@code AccountExistsEmailSender} are enforced through
 * the Spring proxy, before any collaborator is reached. The implementations carry no checks of their own, so a direct
 * unit test can't see these.
 */
class EmailVerificationValidationTest {

    private static final String BLANK = " ";
    private static final String TOKEN = "verification-token";
    private static final String TOO_LONG_TOKEN = "t".repeat(MAX_TOKEN_LENGTH + 1);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final RateLimitBuckets rateLimitBuckets = mock(RateLimitBuckets.class);
    private final NotificationApi notificationApi = mock(NotificationApi.class);

    /**
     * Verifies {@code verify} refuses a blank or too long token and a blank client IP, before the rate limit or
     * VerificationModule is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void verifyRefusesInvalidArguments() {
        runner().run(context -> {
            VerifyEmailService verifyEmailService = context.getBean(VerifyEmailService.class);

            assertRefused(() -> verifyEmailService.verify(null, CLIENT_IP));
            assertRefused(() -> verifyEmailService.verify(BLANK, CLIENT_IP));
            assertRefused(() -> verifyEmailService.verify(TOO_LONG_TOKEN, CLIENT_IP));
            assertRefused(() -> verifyEmailService.verify(TOKEN, BLANK));
            verifyNoInteractions(rateLimitService, verificationApi, appUserRepo);
        });
    }

    /**
     * Verifies {@code resend}, {@code resendAfterSignIn} and {@code sendAfterSignUp} refuse a missing or invalid user,
     * a blank email and a blank client IP, before the rate limit is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void resendRefusesInvalidArguments() {
        runner().run(context -> {
            VerificationResendService verificationResendService = context.getBean(VerificationResendService.class);
            AppUserModel user = appUser(Ids.newId(), null);
            AppUserModel nameless = new AppUserModel(Ids.newId(), PASSWORD_HASH, AUTH_VERSION, BLANK, LAST_NAME, null,
                    EMAIL, null);

            assertRefused(() -> verificationResendService.resend(BLANK, CLIENT_IP));
            assertRefused(() -> verificationResendService.resend(EMAIL, BLANK));
            assertRefused(() -> verificationResendService.resendAfterSignIn(null, EMAIL, CLIENT_IP));
            assertRefused(() -> verificationResendService.resendAfterSignIn(nameless, EMAIL, CLIENT_IP));
            assertRefused(() -> verificationResendService.resendAfterSignIn(user, BLANK, CLIENT_IP));
            assertRefused(() -> verificationResendService.resendAfterSignIn(user, EMAIL, BLANK));
            assertRefused(() -> verificationResendService.sendAfterSignUp(BLANK, CLIENT_IP));
            assertRefused(() -> verificationResendService.sendAfterSignUp(EMAIL, null));
            verifyNoInteractions(rateLimitService, appUserRepo);
        });
    }

    /**
     * Verifies {@code reserveResend} and {@code restartResendCooldown} refuse a blank email, and
     * {@code requireInviteAllowed} a null business, before Redis is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rateLimitRefusesBlankEmail() {
        runner().run(context -> {
            RateLimitService validatedRateLimitService = context.getBean(RateLimitService.class);

            assertRefused(() -> validatedRateLimitService.reserveResend(BLANK));
            assertRefused(() -> validatedRateLimitService.restartResendCooldown(null));
            assertRefused(() -> validatedRateLimitService.requireInviteAllowed(null));
            verifyNoInteractions(rateLimitBuckets);
        });
    }

    /**
     * Verifies {@code send} and {@code sendAccountExists} refuse a null user, a blank email and a blank first name,
     * and {@code sendInvite} a null invite or any blank text, before VerificationModule is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void senderRefusesInvalidArguments() {
        runner().run(context -> {
            VerificationEmailSender verificationEmailSender = context.getBean(VerificationEmailSender.class);

            assertRefused(() -> verificationEmailSender.send(null, EMAIL, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.send(Ids.newId(), BLANK, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.send(Ids.newId(), EMAIL, BLANK));
            assertRefused(() -> verificationEmailSender.sendAccountExists(null, EMAIL, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.sendAccountExists(Ids.newId(), BLANK, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.sendAccountExists(Ids.newId(), EMAIL, BLANK));
            assertRefused(() -> verificationEmailSender.sendInvite(null, EMAIL, FIRST_NAME, BUSINESS_NAME));
            assertRefused(() -> verificationEmailSender.sendInvite(Ids.newId(), BLANK, FIRST_NAME, BUSINESS_NAME));
            assertRefused(() -> verificationEmailSender.sendInvite(Ids.newId(), EMAIL, BLANK, BUSINESS_NAME));
            assertRefused(() -> verificationEmailSender.sendInvite(Ids.newId(), EMAIL, FIRST_NAME, BLANK));
            verifyNoInteractions(verificationApi);
        });
    }

    /**
     * Verifies {@code AccountExistsEmailSender.send} refuses a null user, a blank email and a blank first name before
     * NotificationModule is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void accountExistsSenderRefusesInvalidArguments() {
        runner().run(context -> {
            AccountExistsEmailSender accountExistsEmailSender = context.getBean(AccountExistsEmailSender.class);

            assertRefused(() -> accountExistsEmailSender.send(null, EMAIL, FIRST_NAME));
            assertRefused(() -> accountExistsEmailSender.send(Ids.newId(), BLANK, FIRST_NAME));
            assertRefused(() -> accountExistsEmailSender.send(Ids.newId(), EMAIL, BLANK));
            verifyNoInteractions(notificationApi);
        });
    }

    /**
     * Builds a context with method validation, the two services, a real rate limiter on mocked buckets and both
     * senders, their other collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(VerifyEmailService.class, () -> new VerifyEmailServiceImpl(CLOCK, appUserRepo,
                        verificationApi, rateLimitService, mock()))
                .withBean(VerificationResendService.class, () -> new VerificationResendServiceImpl(CLOCK,
                        mock(SignUpRepo.class), appUserRepo, rateLimitService, mock(), mock(), mock()))
                .withBean(RateLimitService.class, () -> new RateLimitServiceImpl(rateLimitBuckets,
                        boundProperties(Map.of())))
                .withBean(VerificationEmailSender.class, () -> new VerificationEmailSender(verificationApi))
                .withBean(AccountExistsEmailSender.class, () -> new AccountExistsEmailSender(
                        boundProperties(Map.of(SIGN_IN_URL_SETTING, SIGN_IN_URL)), notificationApi));
    }

    /**
     * Asserts {@code call} is refused with {@code ConstraintViolationException}.
     *
     * @param call the call through the proxy
     */
    private static void assertRefused(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ConstraintViolationException.class);
    }
}
