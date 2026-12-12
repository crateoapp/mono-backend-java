package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.constant.PasswordConstants.MAX_PASSWORD_LENGTH;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.component.VerificationEmailSender;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.PasswordEncoderService;
import com.crateo.auth.core.service.PasswordResetService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.auth.core.service.UserCredentialService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.verification.api.VerificationApi;
import jakarta.validation.ConstraintViolationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code PasswordResetService}, {@code UserCredentialService} and
 * {@code VerificationEmailSender.sendPasswordReset} are enforced through the Spring proxy, before any collaborator is
 * reached. The implementations carry no checks of their own, so a direct unit test can't see these.
 */
class PasswordResetValidationTest {

    private static final String BLANK = " ";
    private static final String TOKEN = "reset-token";
    private static final String TOO_LONG_TOKEN = "t".repeat(MAX_TOKEN_LENGTH + 1);
    private static final String TOO_LONG_PASSWORD = "P1".repeat(MAX_PASSWORD_LENGTH);

    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final VerificationApi verificationApi = mock(VerificationApi.class);
    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final RefreshTokenRepo refreshTokenRepo = mock(RefreshTokenRepo.class);
    private final PasswordEncoderService passwordEncoderService = mock(PasswordEncoderService.class);

    /**
     * Verifies {@code requestReset} refuses a blank email or client IP, and {@code confirmReset} a blank client IP, a
     * blank or too long token and a blank or too long password, before the rate limit is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void passwordResetRefusesInvalidArguments() {
        runner().run(context -> {
            PasswordResetService passwordResetService = context.getBean(PasswordResetService.class);

            assertRefused(() -> passwordResetService.requestReset(BLANK, CLIENT_IP));
            assertRefused(() -> passwordResetService.requestReset(EMAIL, null));
            assertRefused(() -> passwordResetService.confirmReset(BLANK, TOKEN, NEW_PASSWORD));
            assertRefused(() -> passwordResetService.confirmReset(CLIENT_IP, BLANK, NEW_PASSWORD));
            assertRefused(() -> passwordResetService.confirmReset(CLIENT_IP, TOO_LONG_TOKEN, NEW_PASSWORD));
            assertRefused(() -> passwordResetService.confirmReset(CLIENT_IP, TOKEN, null));
            assertRefused(() -> passwordResetService.confirmReset(CLIENT_IP, TOKEN, TOO_LONG_PASSWORD));
            verifyNoInteractions(rateLimitService, passwordEncoderService, verificationApi, appUserRepo);
        });
    }

    /**
     * Verifies {@code changePassword} refuses a null user and a blank hash before the database is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void userCredentialRefusesInvalidArguments() {
        runner().run(context -> {
            UserCredentialService userCredentialService = context.getBean(UserCredentialService.class);

            assertRefused(() -> userCredentialService.changePassword(null, PASSWORD_HASH));
            assertRefused(() -> userCredentialService.changePassword(Ids.newId(), BLANK));
            verifyNoInteractions(appUserRepo, refreshTokenRepo);
        });
    }

    /**
     * Verifies {@code sendPasswordReset} refuses a null user, a blank email and a blank first name before
     * VerificationModule is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void senderRefusesInvalidArguments() {
        runner().run(context -> {
            VerificationEmailSender verificationEmailSender = context.getBean(VerificationEmailSender.class);

            assertRefused(() -> verificationEmailSender.sendPasswordReset(null, EMAIL, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.sendPasswordReset(Ids.newId(), BLANK, FIRST_NAME));
            assertRefused(() -> verificationEmailSender.sendPasswordReset(Ids.newId(), EMAIL, BLANK));
            verifyNoInteractions(verificationApi);
        });
    }

    /**
     * Builds a context with method validation, the two services and the sender, their collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(PasswordResetService.class, () -> new PasswordResetServiceImpl(CLOCK, appUserRepo,
                        properties(), verificationApi, rateLimitService, mock(), mock(), mock(),
                        passwordEncoderService, mock()))
                .withBean(UserCredentialService.class,
                        () -> new UserCredentialServiceImpl(CLOCK, appUserRepo, refreshTokenRepo))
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
