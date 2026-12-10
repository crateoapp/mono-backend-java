package com.crateo.auth.core.service;

import static com.crateo.auth.core.constant.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;

import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.Rotation;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.model.TokenOwner;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.annotation.Validated;

/**
 * Issues, rotates and revokes refresh tokens (design doc §8, PRD protection 4). Each sign-in starts a family; each
 * use exchanges the token for the next one in the family. A token used again after its grace period means it was
 * copied, so the whole family is revoked and every holder must sign in again.
 *
 * <p>Callers run these methods in {@code TenantContext.callAsSystem}: a refresh request carries no access token, so no
 * tenant is known until the token is found.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface RefreshTokenService {

    /**
     * Starts a new family for a session of {@code userId} in {@code tenantId} and returns its first token. Only the
     * token's SHA-256 is stored.
     *
     * @param userId   the user
     * @param tenantId the business the session is for
     * @return the token, shown to the client once
     * @throws ConstraintViolationException when an argument is null
     */
    IssuedToken issue(@NotNull UUID userId, @NotNull TenantId tenantId);

    /**
     * Returns who {@code token} belongs to, without locking its row, so the caller can read the session's access
     * before {@code rotate} opens its transaction.
     *
     * @param token the refresh token the client sent
     * @return the owner, or empty when the token is unknown
     * @throws ConstraintViolationException when {@code token} is blank or too long
     */
    Optional<TokenOwner> owner(@NotBlank @Size(max = MAX_REFRESH_TOKEN_LENGTH) String token);

    /**
     * Exchanges {@code token} for the next token of its family, holding the token's row lock until commit so two
     * requests with the same token are decided one after the other. Checks, in order: the token is known, its family
     * is not revoked, it was not used before (a use within the grace period is a client retry and is refused without
     * harm; a later one revokes the family), it has not expired, and {@code access} is present (otherwise the user
     * has no active membership in the business, and the family is revoked). Then marks it rotated and issues the next
     * token, returned with {@code access}.
     *
     * @param token  the refresh token the client sent
     * @param access the access the new access token must carry, read for {@code owner(token)} before this call; null
     *               when the owner has none
     * @return {@code Rotated} with the next token and {@code access}, or {@code Rejected} with the reason
     * @throws ConstraintViolationException when {@code token} is blank or too long
     * @throws IllegalArgumentException     when {@code access} is for another user or business than the token
     */
    Rotation rotate(@NotBlank @Size(max = MAX_REFRESH_TOKEN_LENGTH) String token, @Nullable SessionAccess access);

    /**
     * Revokes the whole family of {@code token}, as at sign-out. An unknown token changes nothing.
     *
     * @param token the refresh token the client sent
     * @return who the token belonged to, or empty when it is unknown
     * @throws ConstraintViolationException when {@code token} is blank or too long
     */
    Optional<TokenOwner> revoke(@NotBlank @Size(max = MAX_REFRESH_TOKEN_LENGTH) String token);
}
