package com.crateo.auth.core.service;

import com.crateo.auth.core.model.IssuedTokens;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.annotation.Validated;

/**
 * Starts, refreshes and ends signed-in sessions: an access token plus a refresh token per session. Runs the database
 * work in {@code TenantContext.callAsSystem}, since these requests carry no access token and so no tenant. Every
 * refusal and every sign-out is written to the security audit log; successful refreshes are not, to keep the log to
 * what an investigation needs.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SessionService {

    /**
     * Starts a session with {@code access}: a new refresh-token family and an access token carrying its claims.
     *
     * @param access what the access token carries
     * @return the session's tokens
     * @throws ConstraintViolationException when {@code access} is null or invalid
     */
    IssuedTokens start(@NotNull @Valid SessionAccess access);

    /**
     * Exchanges {@code token} for a new pair of tokens. Guard: the client IP must have requests left. A missing or
     * malformed token is refused without touching the database or the audit log. A refused rotation is audited with
     * its reason and the token's owner, after its transaction committed (so a revoked family stays revoked).
     *
     * @param token    the refresh token from the cookie or the request body, if any
     * @param clientIp the caller's IP address
     * @return the new access token and the next refresh token of the family
     * @throws ConstraintViolationException when {@code clientIp} is blank
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} when the IP has no requests left, or
     *                                      {@code AUTH_INVALID_REFRESH_TOKEN} when the token is missing, unknown,
     *                                      expired, revoked, reused, or the user lost access to the business
     */
    IssuedTokens refresh(@Nullable String token, @NotBlank String clientIp);

    /**
     * Ends the session of {@code token} by revoking its family, and audits the sign-out of its owner. Always
     * succeeds for a missing, malformed or unknown token, so a client can always clear its own state. Guard: the
     * client IP must have requests left.
     *
     * @param token    the refresh token from the cookie or the request body, if any
     * @param clientIp the caller's IP address
     * @throws ConstraintViolationException when {@code clientIp} is blank
     * @throws CrateoException              with {@code COMMON_RATE_LIMITED} when the IP has no requests left
     */
    void signOut(@Nullable String token, @NotBlank String clientIp);
}
