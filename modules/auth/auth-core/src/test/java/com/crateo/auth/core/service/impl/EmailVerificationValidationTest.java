package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.component.RateLimitBuckets;
import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.model.AppUserModel;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.VerificationResendService;
import com.crateo.auth.core.service.VerifyEmailService;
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
 * {@code RateLimitService} and {@code VerificationEmailSender} are enforced through the Spring proxy, before any
 * collaborator is reached. The implementations carry no checks of their own, so a direct unit test can't see these.
 */
class EmailVerificationValidationTest {

    private static final String BLANK = " ";
    private static final String TOKEN = "verification-token";
    private static final String TOO_LONG_TOKEN = "t".repeat(MAX_TOKEN_LENGTH + 1);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final RateLimitBuckets rateLimitBuckets = mock(RateLimitBuckets.class);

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
     * Verifies {@code resend} and {@code resendAfterSignIn} refuse a missing or invalid user, a blank email and a
     * blank client IP, before the rate limit is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void resendRefusesInvalidArguments() {
        runner().run(context -> {
            VerificationResendService verificationResendService = context.getBean(VerificationResendService.class);
            AppUserModel user = new AppUserModel(Ids.newId(), PASSWORD_HASH, AUTH_VERSION, FIRST_NAME, null);
            AppUserModel nameless = new AppUserModel(Ids.newId(), PASSWORD_HASH, AUTH_VERSION, BLANK, null);

            assertRefused(() -> verificationResendService.resend(BLANK, CLIENT_IP));
            assertRefused(() -> verificationResendService.resend(EMAIL, BLANK));
            assertRefused(() -> verificationResendService.resendAfterSignIn(null, EMAIL, CLIENT_IP));
            assertRefused(() -> verificationResendService.resendAfterSignIn(nameless, EMAIL, CLIENT_IP));
            assertRefused(() -> verificationResendService.resendAfterSignIn(user, BLANK, CLIENT_IP));
            assertRefused(() -> verificationResendService.resendAfterSignIn(user, EMAIL, BLANK));
            verifyNoInteractions(rateLimitService, appUserRepo);
        });
    }

    /**
     * Verifies {@code reserveResend} and {@code restartResendCooldown} refuse a blank email before Redis is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rateLimitRefusesBlankEmail() {
        runner().run(context -> {
            RateLimitService validatedRateLimitService = context.getBean(RateLimitService.class);

            assertRefused(() -> validatedRateLimitService.reserveResend(BLANK));
            assertRefused(() -> validatedRateLimitService.restartResendCooldown(null));
            verifyNoInteractions(rateLimitBuckets);
        });
    }

    /**
     * Verifies {@code send} refuses a null user, a blank email and a blank first name before VerificationModule is
     * reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void senderRefusesInvalidArguments() {
        runner().run(context -> {
            VerificationEmailSender verificationEmailSender = context.getBean(VerificationEmailSender.class);

            assertRefused(() -> verificationEmailSender.send(null, EMAIL, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.send(Ids.newId(), BLANK, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.send(Ids.newId(), EMAIL, BLANK));
            verifyNoInteractions(verificationApi);
        });
    }

    /**
     * Builds a context with method validation, the two services, a real rate limiter on mocked buckets and the
     * sender, their other collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(VerifyEmailService.class, () -> new VerifyEmailServiceImpl(CLOCK, appUserRepo,
                        verificationApi, rateLimitService, mock()))
                .withBean(VerificationResendService.class, () -> new VerificationResendServiceImpl(CLOCK,
                        mock(SignUpRepo.class), appUserRepo, rateLimitService, mock(), mock()))
                .withBean(RateLimitService.class, () -> new RateLimitServiceImpl(rateLimitBuckets,
                        boundProperties(Map.of())))
                .withBean(VerificationEmailSender.class, () -> new VerificationEmailSender(verificationApi));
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
