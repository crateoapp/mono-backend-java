package com.crateo.platform.core.job;

import static com.crateo.platform.core.job.JobConstants.MSG_INVALID_CRON;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The value is a Spring cron expression (six fields, seconds first, e.g. {@code 0 0 3 * * *}), checked by the same
 * parser the scheduler uses. Put it on every job's cron setting, so a typo stops startup with the setting's name.
 * {@code null} counts as valid; add {@code @NotBlank} to require a value.
 */
@Documented
@Constraint(validatedBy = ValidCronValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidCron {

    /**
     * Returns the message reported when the value is not a cron expression.
     *
     * @return the message
     */
    String message() default MSG_INVALID_CRON;

    /**
     * Returns the validation groups.
     *
     * @return the groups
     */
    Class<?>[] groups() default {};

    /**
     * Returns the payload.
     *
     * @return the payload
     */
    Class<? extends Payload>[] payload() default {};
}
