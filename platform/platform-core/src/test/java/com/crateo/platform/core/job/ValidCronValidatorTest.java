package com.crateo.platform.core.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests {@code ValidCronValidator}: Spring's six-field cron expressions pass, anything else fails, and {@code null} is
 * left to {@code @NotNull}.
 */
class ValidCronValidatorTest {

    private final ValidCronValidator validator = new ValidCronValidator();
    private final ConstraintValidatorContext context = mock(ConstraintValidatorContext.class);

    /**
     * Verifies valid expressions pass.
     *
     * @param cron the expression
     */
    @ParameterizedTest
    @ValueSource(strings = {"0 0 3 * * *", "*/30 * * * * MON-FRI", "@daily"})
    void acceptsValidExpressions(String cron) {
        assertThat(validator.isValid(cron, context)).isTrue();
    }

    /**
     * Verifies invalid expressions fail, including Unix's five-field form.
     *
     * @param cron the expression
     */
    @ParameterizedTest
    @ValueSource(strings = {"not a cron", "0 3 * * *", "", "   ", "61 0 3 * * *"})
    void rejectsInvalidExpressions(String cron) {
        assertThat(validator.isValid(cron, context)).isFalse();
    }

    /**
     * Verifies {@code null} passes, so it is reported once, by {@code @NotNull} or {@code @NotBlank}.
     */
    @Test
    void acceptsNull() {
        assertThat(validator.isValid(null, context)).isTrue();
    }
}
