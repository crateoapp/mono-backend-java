package com.crateo.auth.core.service;

import static com.crateo.auth.core.constant.TokenConstants.MAX_REFRESH_TOKEN_LENGTH;

import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.Rotation;
import com.crateo.auth.core.model.TokenOwner;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import java.util.UUID;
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
     * Starts a new family for a session of {@code userId} in {@code businessId} and returns its first token. Only the
     * token's SHA-256 is stored.
     *
     * @param userId     the user
     * @param businessId the business the session is for
     * @return the token, shown to the client once
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    IssuedToken issue(@NotNull UUID userId, @NotNull UUID businessId);

    /**
     * Exchanges {@code token} for the next token of its family, holding the token's row lock until commit so two
     * requests with the same token are decided one after the other. Checks, in order: the token is known, its family
     * is not revoked, it was not used before (a use within the grace period is a client retry and is refused without
     * harm; a later one revokes the family), it has not expired, and the user still has an active membership in the
     * business (otherwise the family is revoked). Then marks it rotated and issues the next token, with the access the
     * new access token must carry.
     *
     * @param token the refresh token the client sent
     * @return {@code Rotated} with the next token and the current access, or {@code Rejected} with the reason
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code token} is blank or too long
     */
    Rotation rotate(@NotBlank @Size(max = MAX_REFRESH_TOKEN_LENGTH) String token);

    /**
     * Revokes the whole family of {@code token}, as at sign-out. An unknown token changes nothing.
     *
     * @param token the refresh token the client sent
     * @return who the token belonged to, or empty when it is unknown
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code token} is blank or too long
     */
    Optional<TokenOwner> revoke(@NotBlank @Size(max = MAX_REFRESH_TOKEN_LENGTH) String token);
}
