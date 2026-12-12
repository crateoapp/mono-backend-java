package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.EmailVerificationConstants.DEFAULT_RESEND_COOLDOWN;
import static com.crateo.auth.core.constant.EmailVerificationConstants.MIN_RESEND_COOLDOWN_SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.DurationStyle;

/**
 * Tests the {@code crateo.auth.email-verification} settings: the defaults bind and pass validation, the minimum
 * cooldown is accepted, and a shorter cooldown or an empty resend pool is refused.
 */
class EmailVerificationPropertiesTest {

    private static final String RESEND_COOLDOWN = "email-verification.resend-cooldown";
    private static final String RESEND_COOLDOWN_PROPERTY = "resendCooldown";
    private static final String SECONDS_FORMAT = "%ds";
    private static final long ONE_SECOND = 1L;
    private static final String CORE_POOL_SIZE = "email-verification.executor.core-pool-size";
    private static final String CORE_POOL_SIZE_PROPERTY = "executor.corePoolSize";
    private static final String NO_THREADS = "0";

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
        AuthProperties.EmailVerification settings = boundProperties(Map.of()).emailVerification();

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.resendCooldown()).isEqualTo(DurationStyle.detectAndParse(DEFAULT_RESEND_COOLDOWN));
        assertThat(settings.executor()).isEqualTo(boundProperties(Map.of()).signUpSaga().executor());
    }

    /**
     * Verifies a resend pool with no threads is refused on {@code executor.corePoolSize}.
     */
    @Test
    void refusesEmptyResendPool() {
        AuthProperties.EmailVerification settings = boundProperties(Map.of(CORE_POOL_SIZE, NO_THREADS))
                .emailVerification();

        assertThat(validator.validate(settings)).extracting(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .containsExactly(CORE_POOL_SIZE_PROPERTY);
    }

    /**
     * Verifies the minimum cooldown is accepted.
     */
    @Test
    void acceptsMinimum() {
        AuthProperties.EmailVerification settings = bind(MIN_RESEND_COOLDOWN_SECONDS);

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.resendCooldown()).isEqualTo(Duration.ofSeconds(MIN_RESEND_COOLDOWN_SECONDS));
    }

    /**
     * Verifies a cooldown below the minimum is refused on {@code resendCooldown}.
     */
    @Test
    void refusesBelowMinimum() {
        AuthProperties.EmailVerification settings = bind(MIN_RESEND_COOLDOWN_SECONDS - ONE_SECOND);

        assertThat(validator.validate(settings)).extracting(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .containsExactly(RESEND_COOLDOWN_PROPERTY);
    }

    /**
     * Binds a resend cooldown of {@code seconds}.
     *
     * @param seconds the cooldown in seconds
     * @return the bound settings
     */
    private static AuthProperties.EmailVerification bind(long seconds) {
        return boundProperties(Map.of(RESEND_COOLDOWN, String.format(SECONDS_FORMAT, seconds))).emailVerification();
    }
}
