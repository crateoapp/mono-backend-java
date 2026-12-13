package com.crateo.auth.core.service.session;

import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.SessionAccess;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Issues access tokens (design doc §8): RS256 JWTs, 15 minutes by default, with the claims
 * {@code platform-security}'s {@code CrateoJwtConverter} reads: {@code sub}, {@code bid}, {@code acl}, {@code av},
 * {@code given_name}, {@code family_name}, {@code email} and, when set, {@code middle_name}; plus {@code iss},
 * {@code aud}, {@code iat}, {@code exp} and a unique {@code jti}.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface AccessTokenService {

    /**
     * Issues an access token for {@code access}.
     *
     * @param access the user, business, roles, authorization version and identity
     * @return the token and its expiry
     * @throws ConstraintViolationException when {@code access} is null or invalid
     */
    IssuedToken issue(@NotNull @Valid SessionAccess access);
}
