package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.dto.request.signup.SignUpReq;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.password.PasswordEncoderService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.auth.core.service.signup.SignUpRecordService;
import com.crateo.auth.core.service.signup.SignUpSagaService;
import com.crateo.auth.core.service.signup.SignUpService;
import jakarta.validation.ConstraintViolationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code SignUpService}, {@code SignUpRecordService} and {@code SignUpSagaService} are
 * enforced through the Spring proxy, before any collaborator is reached. The implementations carry no checks of their
 * own, so a direct unit test can't see these.
 */
class SignUpServicesValidationTest {

    private static final String BLANK = " ";
    private static final String SHORT_PASSWORD = "Ab1";
    private static final String ONE_WORD_BUSINESS = "Okafor";

    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final PasswordEncoderService passwordEncoderService = mock(PasswordEncoderService.class);
    private final SignUpRepo signUpRepo = mock(SignUpRepo.class);
    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);

    /**
     * Verifies {@code signUp} refuses a missing request, an invalid one (one-word business name, short password) and
     * a blank client IP, before the rate limit or the hash runs.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void signUpRefusesInvalidArguments() {
        runner().run(context -> {
            SignUpService signUpService = context.getBean(SignUpService.class);

            assertRefused(() -> signUpService.signUp(null, CLIENT_IP));
            assertRefused(() -> signUpService.signUp(request(ONE_WORD_BUSINESS, NEW_PASSWORD), CLIENT_IP));
            assertRefused(() -> signUpService.signUp(request(BUSINESS_NAME, SHORT_PASSWORD), CLIENT_IP));
            assertRefused(() -> signUpService.signUp(request(BUSINESS_NAME, NEW_PASSWORD), BLANK));
            verifyNoInteractions(rateLimitService, passwordEncoderService);
        });
    }

    /**
     * Verifies {@code open}, {@code createOwner} and {@code advance} refuse null arguments before any write.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void recordServiceRefusesNullArguments() {
        runner().run(context -> {
            SignUpRecordService signUpRecordService = context.getBean(SignUpRecordService.class);
            SignUp signUp = mock(SignUp.class);

            assertRefused(() -> signUpRecordService.open(null));
            assertRefused(() -> signUpRecordService.createOwner(null));
            assertRefused(() -> signUpRecordService.advance(null, SignUpStatus.USER_CREATED,
                    SignUpStatus.BUSINESS_CREATED));
            assertRefused(() -> signUpRecordService.advance(signUp, null, SignUpStatus.BUSINESS_CREATED));
            assertRefused(() -> signUpRecordService.advance(signUp, SignUpStatus.USER_CREATED, null));
            verifyNoInteractions(signUpRepo, appUserRepo);
        });
    }

    /**
     * Verifies {@code resume} refuses a null sign-up before claiming anything.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void sagaRefusesNullSignUp() {
        runner().run(context -> {
            SignUpSagaService signUpSagaService = context.getBean(SignUpSagaService.class);

            assertRefused(() -> signUpSagaService.resume(null));
            verifyNoInteractions(signUpRepo);
        });
    }

    /**
     * Builds a context with method validation and the three services, their collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(SignUpService.class, () -> new SignUpServiceImpl(rateLimitService,
                        mock(SignUpRecordService.class), mock(), passwordEncoderService, mock()))
                .withBean(SignUpRecordService.class, () -> new SignUpRecordServiceImpl(mock(), signUpRepo,
                        appUserRepo, mock(), mock(), mock()))
                .withBean(SignUpSagaService.class, () -> new SignUpSagaServiceImpl(mock(), mock(), signUpRepo,
                        appUserRepo, mock(), mock(), mock(), mock(), mock(), mock()));
    }

    /**
     * Builds a request with {@code businessName} and {@code password}, every other part valid.
     *
     * @param businessName the business name
     * @param password     the password
     * @return the request
     */
    private static SignUpReq request(String businessName, String password) {
        return new SignUpReq(businessName, FIRST_NAME, LAST_NAME, null, EMAIL, password);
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
