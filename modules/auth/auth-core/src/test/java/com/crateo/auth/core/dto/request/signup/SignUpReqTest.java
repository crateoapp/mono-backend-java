package com.crateo.auth.core.dto.request.signup;

import static com.crateo.auth.core.AuthTestFixtures.BUSINESS_NAME;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.constant.password.PasswordConstants.FIELD_PASSWORD;
import static com.crateo.auth.core.constant.password.PasswordConstants.MSG_NEW_PASSWORD_RULE;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_NAME;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bean Validation of {@code SignUpReq}: the new-password rule (length, an uppercase letter and a digit) and
 * CustomerModule's two-word business name rule.
 */
class SignUpReqTest {

    private static final String NO_UPPERCASE = "market-day-2026";
    private static final String NO_DIGIT = "Market-Day-Today";
    private static final String SHORT_PASSWORD = "Market1";
    private static final String ONE_WORD_BUSINESS = "Okafor";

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
     * Verifies a request with a two-word business name and a password meeting the rule is valid.
     */
    @Test
    void acceptsValidRequest() {
        assertThat(validator.validate(request(BUSINESS_NAME, NEW_PASSWORD))).isEmpty();
    }

    /**
     * Verifies a password with no uppercase letter or no digit is refused with the rule's message.
     *
     * @param password the password as sent
     */
    @ParameterizedTest
    @ValueSource(strings = {NO_UPPERCASE, NO_DIGIT})
    void refusesPasswordBreakingTheRule(String password) {
        Set<ConstraintViolation<SignUpReq>> violations = validator.validate(request(BUSINESS_NAME, password));

        assertThat(violations).singleElement().satisfies(violation -> {
            assertThat(violation.getPropertyPath()).hasToString(FIELD_PASSWORD);
            assertThat(violation.getMessage()).isEqualTo(MSG_NEW_PASSWORD_RULE);
        });
    }

    /**
     * Verifies a password shorter than the minimum is refused, even when it has an uppercase letter and a digit.
     */
    @Test
    void refusesShortPassword() {
        assertThat(validator.validate(request(BUSINESS_NAME, SHORT_PASSWORD)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly(FIELD_PASSWORD);
    }

    /**
     * Verifies a one-word business name is refused.
     */
    @Test
    void refusesOneWordBusinessName() {
        assertThat(validator.validate(request(ONE_WORD_BUSINESS, NEW_PASSWORD)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly(FIELD_BUSINESS_NAME);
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
}
