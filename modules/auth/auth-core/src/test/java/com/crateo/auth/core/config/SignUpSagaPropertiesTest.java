package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_LEASE;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RECOVERY_CRON;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_1;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_2;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_3;
import static com.crateo.auth.core.constant.signup.SignUpConstants.DEFAULT_SIGN_UP_RETRY_DELAY_4;
import static com.crateo.auth.core.constant.signup.SignUpConstants.FIRST_ATTEMPT;
import static com.crateo.auth.core.constant.signup.SignUpConstants.MAX_SIGN_UP_RECOVERY_BATCH_SIZE;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.convert.DurationStyle;

/**
 * Tests the {@code crateo.auth.sign-up-saga} settings: the defaults bind and pass validation, {@code maxAttempts}
 * counts the first run, and settings out of range are refused.
 */
class SignUpSagaPropertiesTest {

    private static final String LEASE = "sign-up-saga.lease";
    private static final String RETRY_DELAYS = "sign-up-saga.retry-delays";
    private static final String CORE_POOL_SIZE = "sign-up-saga.executor.core-pool-size";
    private static final String BATCH_SIZE = "sign-up-saga.recovery.batch-size";
    private static final String CRON = "sign-up-saga.recovery.cron";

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
     * Verifies the defaults bind, pass validation, and give one run plus one per retry delay.
     */
    @Test
    void defaultsBindAndAreValid() {
        AuthProperties.SignUpSaga settings = boundProperties(Map.of()).signUpSaga();

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.lease()).isEqualTo(DurationStyle.detectAndParse(DEFAULT_SIGN_UP_LEASE));
        assertThat(settings.retryDelays()).containsExactlyElementsOf(Stream.of(DEFAULT_SIGN_UP_RETRY_DELAY_1,
                DEFAULT_SIGN_UP_RETRY_DELAY_2, DEFAULT_SIGN_UP_RETRY_DELAY_3, DEFAULT_SIGN_UP_RETRY_DELAY_4)
                .map(DurationStyle::detectAndParse).toList());
        assertThat(settings.maxAttempts()).isEqualTo(settings.retryDelays().size() + FIRST_ATTEMPT);
        assertThat(settings.recovery().cron()).isEqualTo(DEFAULT_SIGN_UP_RECOVERY_CRON);
    }

    /**
     * Verifies {@code maxAttempts} follows the configured delays.
     */
    @Test
    void maxAttemptsFollowsDelays() {
        Duration delay = DurationStyle.detectAndParse(DEFAULT_SIGN_UP_RETRY_DELAY_1);
        AuthProperties.SignUpSaga settings = boundProperties(Map.of(RETRY_DELAYS, DEFAULT_SIGN_UP_RETRY_DELAY_1))
                .signUpSaga();

        assertThat(settings.retryDelays()).containsExactly(delay);
        assertThat(settings.maxAttempts()).isEqualTo(FIRST_ATTEMPT + FIRST_ATTEMPT);
    }

    /**
     * Verifies a setting out of range is refused on the named property.
     *
     * @param key      the setting, without the {@code crateo.auth} prefix
     * @param value    the value given
     * @param property the property path the violation names
     */
    @ParameterizedTest
    @CsvSource({
            LEASE + ", 5s, lease",
            RETRY_DELAYS + ", 0s, retryDelays[0].<list element>",
            CORE_POOL_SIZE + ", 0, executor.corePoolSize",
            BATCH_SIZE + ", 0, recovery.batchSize",
            BATCH_SIZE + ", " + (MAX_SIGN_UP_RECOVERY_BATCH_SIZE + 1) + ", recovery.batchSize",
            CRON + ", not-a-cron, recovery.cron"
    })
    void refusesOutOfRange(String key, String value, String property) {
        AuthProperties.SignUpSaga settings = boundProperties(Map.of(key, value)).signUpSaga();

        assertThat(validator.validate(settings)).extracting(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .containsExactly(property);
    }
}
