package com.crateo.auth.core.dto.response;

import com.crateo.auth.core.enums.SignInStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of a successful {@code POST /sign-in}: exactly one of {@code tokens} and {@code selection}, as
 * {@code status} says. Sent with {@code Cache-Control: no-store}.
 *
 * @param status    how the sign-in ended
 * @param tokens    the session's tokens, when {@code SIGNED_IN}
 * @param selection the businesses to choose from, when {@code BUSINESS_SELECTION_REQUIRED}
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SignInRes(
        @NotNull SignInStatus status,
        @Nullable @Valid TokenRes tokens,
        @Nullable @Valid SelectionRes selection
) {

    /**
     * Builds the response of a sign-in into the user's only business.
     *
     * @param tokens the session's tokens
     * @return the response
     */
    public static SignInRes signedIn(@NotNull TokenRes tokens) {
        return new SignInRes(SignInStatus.SIGNED_IN, tokens, null);
    }

    /**
     * Builds the response of a sign-in that needs a business chosen.
     *
     * @param selection the businesses and the selection token
     * @return the response
     */
    public static SignInRes selectionRequired(@NotNull SelectionRes selection) {
        return new SignInRes(SignInStatus.BUSINESS_SELECTION_REQUIRED, null, selection);
    }
}
