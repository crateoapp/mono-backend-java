package com.crateo.auth.core.service;

import com.crateo.auth.core.model.IssuedToken;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Issues and checks business-selection tokens: after a user with several businesses signs in, this short-lived JWT
 * proves the password was already checked, so choosing a business never resends it.
 *
 * <p>Its audience ({@code crateo.auth.tokens.selection-audience}) differs from the API's, and it has no {@code bid}
 * or {@code acl} claims, so {@code platform-security} refuses it as an access token; likewise an access token fails
 * {@code verify}. It is not stored, so it can be used more than once within its lifetime, which only ever leads to
 * tokens for the user's own memberships.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface SelectionTokenService {

    /**
     * Issues a selection token for {@code userId}.
     *
     * @param userId the user who just proved their password
     * @return the token and its expiry
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code userId} is null
     */
    IssuedToken issue(@NotNull UUID userId);

    /**
     * Returns the user a valid selection token was issued to.
     *
     * @param token the selection token
     * @return the user, or empty when the token is malformed, forged, expired, or not a selection token
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code token} is blank
     */
    Optional<UUID> verify(@NotBlank String token);
}
