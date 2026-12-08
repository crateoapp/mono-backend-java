package com.crateo.platform.core.job;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.support.CronExpression;

/**
 * Checks {@code @ValidCron} with Spring's {@code CronExpression}, the parser the scheduler itself uses.
 */
public class ValidCronValidator implements ConstraintValidator<ValidCron, String> {

    /**
     * Tells whether {@code value} is a cron expression.
     *
     * @param value   the value; {@code null} is left to {@code @NotNull} or {@code @NotBlank}
     * @param context the validation context
     * @return {@code true} when {@code value} is null or parses as a cron expression
     */
    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        return Objects.isNull(value) || CronExpression.isValidExpression(value);
    }
}
