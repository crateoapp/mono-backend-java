package com.crateo.verification.core.model;

import com.crateo.notification.api.enums.EmailTemplate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * How a challenge's link is emailed: the template, the template parameter that carries the link, and the web app's
 * page the token is appended to.
 *
 * @param template the email to send; its parameters are {@code PARAM_FIRST_NAME} and {@code urlParam}
 * @param urlParam the template parameter that carries the link
 * @param baseUrl  the web app's page, without a fragment
 */
public record LinkEmail(@NotNull EmailTemplate template, @NotBlank String urlParam, @NotBlank String baseUrl) {
}
