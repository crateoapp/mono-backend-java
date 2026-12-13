package com.crateo.auth.core.dto.request.password;

import static com.crateo.auth.core.AuthTestFixtures.NEW_PASSWORD;
import static com.crateo.auth.core.constant.password.PasswordConstants.MSG_NEW_PASSWORD_RULE;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bean Validation of {@code ConfirmPasswordResetReq}: the new password follows the sign-up rule, and the token is
 * required and bounded.
 */
class ConfirmPasswordResetReqTest {

    private static final String FIELD_NEW_PASSWORD = "newPassword";
    private static final String FIELD_TOKEN = "token";
    private static final String TOKEN = "reset-token";
    private static final String BLANK = " ";
    private static final String TOO_LONG_TOKEN = "t".repeat(MAX_TOKEN_LENGTH + 1);
    private static final String NO_UPPERCASE = "market-day-2026";
    private static final String NO_DIGIT = "Market-Day-Today";
    private static final String SHORT_PASSWORD = "Market1";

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
     * Verifies a token and a password meeting the rule are valid.
     */
    @Test
    void acceptsValidRequest() {
        assertThat(validator.validate(new ConfirmPasswordResetReq(TOKEN, NEW_PASSWORD))).isEmpty();
    }

    /**
     * Verifies a password with no uppercase letter or no digit is refused with the rule's message.
     *
     * @param password the password as sent
     */
    @ParameterizedTest
    @ValueSource(strings = {NO_UPPERCASE, NO_DIGIT})
    void refusesPasswordBreakingTheRule(String password) {
        Set<ConstraintViolation<ConfirmPasswordResetReq>> violations =
                validator.validate(new ConfirmPasswordResetReq(TOKEN, password));

        assertThat(violations).singleElement().satisfies(violation -> {
            assertThat(violation.getPropertyPath()).hasToString(FIELD_NEW_PASSWORD);
            assertThat(violation.getMessage()).isEqualTo(MSG_NEW_PASSWORD_RULE);
        });
    }

    /**
     * Verifies a password shorter than the minimum is refused, even when it has an uppercase letter and a digit.
     */
    @Test
    void refusesShortPassword() {
        assertThat(validator.validate(new ConfirmPasswordResetReq(TOKEN, SHORT_PASSWORD)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly(FIELD_NEW_PASSWORD);
    }

    /**
     * Verifies a blank or too long token is refused.
     */
    @Test
    void refusesInvalidToken() {
        for (String token : List.of(BLANK, TOO_LONG_TOKEN)) {
            assertThat(validator.validate(new ConfirmPasswordResetReq(token, NEW_PASSWORD)))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactly(FIELD_TOKEN);
        }
    }
}
