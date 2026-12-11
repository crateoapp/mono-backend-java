package com.crateo.notification.api.dto.command;

import static com.crateo.notification.api.NotificationApiConstants.FIELD_PARAMS;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_RECIPIENT;
import static com.crateo.notification.api.NotificationApiConstants.FIELD_TEMPLATE;
import static com.crateo.notification.api.NotificationApiConstants.MAX_EMAIL_PARAMS;
import static com.crateo.notification.api.NotificationApiConstants.MAX_EMAIL_PARAM_NAME_LENGTH;
import static com.crateo.notification.api.NotificationApiConstants.MAX_EMAIL_PARAM_VALUE_LENGTH;
import static com.crateo.notification.api.NotificationApiConstants.SEND_EMAIL_COMMAND_TO_STRING_FORMAT;
import static com.crateo.platform.contracts.Constants.EMAIL_PATTERN;
import static com.crateo.platform.contracts.Constants.EMAIL_REGEX;
import static com.crateo.platform.contracts.Constants.MAX_EMAIL_LENGTH;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;

import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

import java.util.Map;

/**
 * Sends one email from a NotificationModule template. NotificationModule stores it, sends it after its own
 * transaction commits and retries it until it is delivered or fails for good; a retry with the same key returns the
 * first delivery's ID without sending again.
 *
 * <p>{@code recipient} is personal data and {@code params} may hold a secret, e.g. a verification link, so
 * {@code toString} shows neither.
 *
 * @param idempotencyKey the command's key, e.g. the verification challenge's ID; a repeat returns the first result
 * @param template       which email to send
 * @param recipient      the address to send it to
 * @param params         the template's parameters by name; must hold every one of {@code template.requiredParams()},
 *                       each non-blank, and may hold others, which are ignored
 */
public record SendEmailCommand(
        @NotNull @Valid IdempotencyKey idempotencyKey,
        @NotNull EmailTemplate template,
        @NotBlank @Size(max = MAX_EMAIL_LENGTH) @Pattern(regexp = EMAIL_REGEX) String recipient,
        @NotNull @Size(max = MAX_EMAIL_PARAMS)
        Map<
            @NotBlank @Size(max = MAX_EMAIL_PARAM_NAME_LENGTH) String,
            @NotNull @Size(max = MAX_EMAIL_PARAM_VALUE_LENGTH) String
        > params
) {

    /**
     * Validates the record, then keeps an unmodifiable copy of {@code params}.
     *
     * @throws CrateoException      with {@code COMMON_VALIDATION_FAILED} when a component is null, {@code recipient}
     *                              is blank, longer than {@code MAX_EMAIL_LENGTH} or not shaped like an email
     *                              address, or a parameter {@code template} requires is missing or blank
     * @throws NullPointerException when {@code params} holds a null name or value
     */
    public SendEmailCommand {
        Guards.requireNonNull(idempotencyKey, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(template, FIELD_TEMPLATE);
        Guards.requireNotBlank(recipient, FIELD_RECIPIENT);
        Guards.requireMaxLength(recipient, MAX_EMAIL_LENGTH, FIELD_RECIPIENT);
        Guards.requireMatches(recipient, EMAIL_PATTERN, FIELD_RECIPIENT);
        Guards.requireNonNull(params, FIELD_PARAMS);
        for (String name : template.requiredParams()) {
            Guards.requireNotBlank(params.get(name), name);
        }
        params = Map.copyOf(params);
    }

    /**
     * Returns the key and template only: {@code recipient} is personal data and {@code params} may hold a secret.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(SEND_EMAIL_COMMAND_TO_STRING_FORMAT, idempotencyKey, template);
    }
}
