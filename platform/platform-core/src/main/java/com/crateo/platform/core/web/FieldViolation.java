package com.crateo.platform.core.web;

import jakarta.validation.constraints.NotBlank;

/**
 * One invalid input in a {@code COMMON_VALIDATION_FAILED} response, listed under the problem's {@code errors}
 * property. The rejected value is deliberately left out, since it may be personal data.
 *
 * @param field   the field or parameter path, e.g. {@code lines[0].quantity}
 * @param message what is wrong with it, e.g. {@code must be greater than 0}
 */
public record FieldViolation(@NotBlank String field, @NotBlank String message) {
}
