package com.crateo.auth.core.dto.request.session;

import static com.crateo.auth.core.constant.AuthWebConstants.MAX_SELECTION_TOKEN_LENGTH;
import static com.crateo.auth.core.constant.AuthWebConstants.SELECT_BUSINESS_REQUEST_TO_STRING_FORMAT;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

/**
 * Body of {@code POST /sign-in/business}.
 *
 * @param selectionToken the token from the sign-in response
 * @param businessId     the chosen business, one of the sign-in response's {@code businessIds}
 */
public record SelectBusinessReq(
        @NotBlank @Size(max = MAX_SELECTION_TOKEN_LENGTH) String selectionToken,
        @NotNull UUID businessId
) {

    /**
     * Describes the request without its token, so it never reaches a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(SELECT_BUSINESS_REQUEST_TO_STRING_FORMAT, businessId);
    }
}
