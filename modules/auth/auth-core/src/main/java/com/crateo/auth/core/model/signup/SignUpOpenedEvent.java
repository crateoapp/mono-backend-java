package com.crateo.auth.core.model.signup;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * In-process event: a sign-up and its user were written. Published inside that transaction;
 * {@code SignUpOpenedListener} starts the saga once it commits.
 *
 * @param signUpId the sign-up
 */
public record SignUpOpenedEvent(@NotNull UUID signUpId) {
}
