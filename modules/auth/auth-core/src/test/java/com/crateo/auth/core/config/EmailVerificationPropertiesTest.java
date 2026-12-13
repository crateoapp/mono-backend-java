package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL;
import static com.crateo.auth.core.AuthTestFixtures.SIGN_IN_URL_SETTING;
import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.DEFAULT_RESEND_COOLDOWN;
import static com.crateo.auth.core.constant.signup.EmailVerificationConstants.MIN_RESEND_COOLDOWN_SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.DurationStyle;

/**
 * Tests the {@code crateo.auth.email-verification} settings: the defaults bind and pass validation, the minimum
 * cooldown is accepted, and a shorter cooldown, an empty resend pool, or a missing or non-web sign-in URL is refused.
 */
class EmailVerificationPropertiesTest {

    private static final String RESEND_COOLDOWN = "email-verification.resend-cooldown";
    private static final String RESEND_COOLDOWN_PROPERTY = "resendCooldown";
    private static final String SECONDS_FORMAT = "%ds";
    private static final long ONE_SECOND = 1L;
    private static final String CORE_POOL_SIZE = "email-verification.executor.core-pool-size";
    private static final String CORE_POOL_SIZE_PROPERTY = "executor.corePoolSize";
    private static final String NO_THREADS = "0";
    private static final String SIGN_IN_URL_PROPERTY = "signInUrl";
    private static final String NON_WEB_URL = "ftp://app.crateo.test/sign-in";

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    /**
     * Builds the validator once for the class.
     */
    @BeforeAll
    static void buildValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    /**
     * Verifies the defaults bind and pass validation, the resend pool taking the sign-up pool's sizes.
     */
    @Test
    void defaultBindsAndIsValid() {
        AuthProperties properties = boundProperties(withSignInUrl(Map.of()));
        AuthProperties.EmailVerification settings = properties.emailVerification();

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.resendCooldown()).isEqualTo(DurationStyle.detectAndParse(DEFAULT_RESEND_COOLDOWN));
        assertThat(settings.executor()).isEqualTo(properties.signUpSaga().executor());
        assertThat(settings.signInUrl()).isEqualTo(SIGN_IN_URL);
    }

    /**
     * Verifies a resend pool with no threads is refused on {@code executor.corePoolSize}.
     */
    @Test
    void refusesEmptyResendPool() {
        assertThat(violations(bind(withSignInUrl(Map.of(CORE_POOL_SIZE, NO_THREADS)))))
                .containsExactly(CORE_POOL_SIZE_PROPERTY);
    }

    /**
     * Verifies the minimum cooldown is accepted.
     */
    @Test
    void acceptsMinimum() {
        AuthProperties.EmailVerification settings = bindCooldown(MIN_RESEND_COOLDOWN_SECONDS);

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.resendCooldown()).isEqualTo(Duration.ofSeconds(MIN_RESEND_COOLDOWN_SECONDS));
    }

    /**
     * Verifies a cooldown below the minimum is refused on {@code resendCooldown}.
     */
    @Test
    void refusesBelowMinimum() {
        assertThat(violations(bindCooldown(MIN_RESEND_COOLDOWN_SECONDS - ONE_SECOND)))
                .containsExactly(RESEND_COOLDOWN_PROPERTY);
    }

    /**
     * Verifies a missing sign-in URL is refused on {@code signInUrl}, since it has no default.
     */
    @Test
    void refusesMissingSignInUrl() {
        assertThat(violations(bind(Map.of()))).containsExactly(SIGN_IN_URL_PROPERTY);
    }

    /**
     * Verifies a sign-in URL that is not {@code http} or {@code https} is refused on {@code signInUrl}.
     */
    @Test
    void refusesNonWebSignInUrl() {
        assertThat(violations(bind(Map.of(SIGN_IN_URL_SETTING, NON_WEB_URL)))).containsExactly(SIGN_IN_URL_PROPERTY);
    }

    /**
     * Binds a resend cooldown of {@code seconds}, with a valid sign-in URL.
     *
     * @param seconds the cooldown in seconds
     * @return the bound settings
     */
    private static AuthProperties.EmailVerification bindCooldown(long seconds) {
        return bind(withSignInUrl(Map.of(RESEND_COOLDOWN, String.format(SECONDS_FORMAT, seconds))));
    }

    /**
     * Binds {@code settings} and returns the {@code email-verification} group.
     *
     * @param settings the settings under {@code crateo.auth}
     * @return the bound settings
     */
    private static AuthProperties.EmailVerification bind(Map<String, String> settings) {
        return boundProperties(settings).emailVerification();
    }

    /**
     * Adds a valid sign-in URL to {@code settings}.
     *
     * @param settings the other settings under {@code crateo.auth}
     * @return a copy of {@code settings} with {@code email-verification.sign-in-url} set
     */
    private static Map<String, String> withSignInUrl(Map<String, String> settings) {
        Map<String, String> all = new HashMap<>(settings);
        all.put(SIGN_IN_URL_SETTING, SIGN_IN_URL);
        return all;
    }

    /**
     * Validates {@code settings} and returns the paths of the violated properties.
     *
     * @param settings the bound settings
     * @return the violated property paths
     */
    private static Iterable<String> violations(AuthProperties.EmailVerification settings) {
        return validator.validate(settings).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .toList();
    }
}
