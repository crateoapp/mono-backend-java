package com.crateo.auth.core.dto.response.session;

import static com.crateo.auth.core.constant.AuthWebConstants.SELECTION_RESPONSE_TO_STRING_FORMAT;

import com.crateo.auth.core.model.session.SignInResult.SelectionRequired;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * The businesses a user may sign in to, and the token that lets them pick one without the password again.
 *
 * @param selectionToken the token for {@code POST /sign-in/business}
 * @param expiresAt      when the token stops working
 * @param businessIds    the businesses to choose from, oldest first
 */
public record SelectionRes(
        @NotBlank String selectionToken,
        @NotNull Instant expiresAt,
        @NotEmpty List<@NotNull UUID> businessIds
) {

    /**
     * Builds the response for {@code selection}.
     *
     * @param selection the sign-in result
     * @return the response
     */
    public static SelectionRes of(@NotNull SelectionRequired selection) {
        return new SelectionRes(selection.selection().value(), selection.selection().expiresAt(),
                                selection.businessIds());
    }

    /**
     * Describes the response without its token, so it never reaches a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(SELECTION_RESPONSE_TO_STRING_FORMAT, expiresAt, businessIds);
    }
}
