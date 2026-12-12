package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.boundProperties;
import static com.crateo.auth.core.constant.CleanupConstants.DEFAULT_SIGN_UP_RETENTION;
import static com.crateo.auth.core.constant.CleanupConstants.MIN_SIGN_UP_RETENTION_DAYS;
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
 * Tests the {@code crateo.auth.cleanup} settings' sign-up retention: the default binds and passes validation, the
 * minimum is accepted, and a shorter retention is refused.
 */
class CleanupPropertiesTest {

    private static final String SIGN_UP_RETENTION = "cleanup.sign-up-retention";
    private static final String SIGN_UP_RETENTION_PROPERTY = "signUpRetention";
    private static final String HOURS_FORMAT = "%dh";
    private static final long HOURS_PER_DAY = 24L;
    private static final long ONE_HOUR = 1L;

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
     * Verifies the defaults bind and pass validation, completed sign-ups being kept {@code DEFAULT_SIGN_UP_RETENTION}.
     */
    @Test
    void defaultBindsAndIsValid() {
        AuthProperties.Cleanup settings = boundProperties(Map.of()).cleanup();

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.signUpRetention()).isEqualTo(DurationStyle.detectAndParse(DEFAULT_SIGN_UP_RETENTION));
    }

    /**
     * Verifies a retention of exactly {@code MIN_SIGN_UP_RETENTION_DAYS} is accepted.
     */
    @Test
    void acceptsMinimum() {
        AuthProperties.Cleanup settings = bindHours(MIN_SIGN_UP_RETENTION_DAYS * HOURS_PER_DAY);

        assertThat(validator.validate(settings)).isEmpty();
        assertThat(settings.signUpRetention()).isEqualTo(Duration.ofDays(MIN_SIGN_UP_RETENTION_DAYS));
    }

    /**
     * Verifies a retention an hour under the minimum is refused on {@code signUpRetention}.
     */
    @Test
    void refusesBelowMinimum() {
        AuthProperties.Cleanup settings = bindHours(MIN_SIGN_UP_RETENTION_DAYS * HOURS_PER_DAY - ONE_HOUR);

        assertThat(validator.validate(settings)).extracting(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .containsExactly(SIGN_UP_RETENTION_PROPERTY);
    }

    /**
     * Binds a sign-up retention of {@code hours}.
     *
     * @param hours the retention in hours
     * @return the bound settings
     */
    private static AuthProperties.Cleanup bindHours(long hours) {
        return boundProperties(Map.of(SIGN_UP_RETENTION, String.format(HOURS_FORMAT, hours))).cleanup();
    }
}
