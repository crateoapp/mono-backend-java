package com.crateo.auth.core.dto.response.session;

import static com.crateo.auth.core.constant.AuthWebConstants.TOKEN_RESPONSE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.session.TokenConstants.TOKEN_TYPE_BEARER;

import com.crateo.auth.core.model.session.IssuedTokens;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A signed-in session's tokens, as sent to the client. Sent with {@code Cache-Control: no-store}.
 *
 * @param businessId            the business the access token is for
 * @param accessToken           the RS256 access token, for the {@code Authorization: Bearer} header
 * @param tokenType             always {@code Bearer}
 * @param accessTokenExpiresAt  when the access token stops working
 * @param refreshToken          the refresh token; left out for the web app, which gets it in the cookie
 * @param refreshTokenExpiresAt when the refresh token stops working unless used first
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TokenRes(
        @NotNull UUID businessId,
        @NotBlank String accessToken,
        @NotBlank String tokenType,
        @NotNull Instant accessTokenExpiresAt,
        @Nullable String refreshToken,
        @NotNull Instant refreshTokenExpiresAt
) {

    /**
     * Builds the response for {@code tokens}, with the refresh token in the body only when {@code refreshInBody}.
     *
     * @param tokens        the session's tokens
     * @param refreshInBody {@code false} for the web app, whose refresh token goes in the cookie
     * @return the response
     */
    public static TokenRes of(@NotNull IssuedTokens tokens, boolean refreshInBody) {
        return new TokenRes(tokens.tenantId().value(),tokens.access().value(), TOKEN_TYPE_BEARER,
                            tokens.access().expiresAt(), refreshInBody ? tokens.refresh().value() : null,
                            tokens.refresh().expiresAt());
    }

    /**
     * Describes the response without its tokens, so they never reach a log.
     *
     * @return the masked description
     */
    @NonNull
    @Override
    public String toString() {
        return String.format(TOKEN_RESPONSE_TO_STRING_FORMAT, businessId, accessTokenExpiresAt, refreshTokenExpiresAt);
    }
}
