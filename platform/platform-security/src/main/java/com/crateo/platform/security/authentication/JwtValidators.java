package com.crateo.platform.security.authentication;

import static com.crateo.platform.security.SecurityConstants.FIELD_AUDIENCE;
import static com.crateo.platform.security.SecurityConstants.FIELD_CLOCK;
import static com.crateo.platform.security.SecurityConstants.FIELD_CLOCK_SKEW;
import static com.crateo.platform.security.SecurityConstants.FIELD_ISSUER;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;

/**
 * Builds the checks every Crateo JWT must pass after its signature: lifetime ({@code exp} required, within a clock
 * skew), issuer, and audience. A missing {@code aud} fails too: {@code JwtClaimValidator} rejects an absent claim
 * before its test runs. Used for access tokens ({@code SecurityConfiguration}) and AuthModule's business-selection
 * tokens, which differ only in audience, skew and clock.
 *
 * <p>Static methods, so the constraints are documentation only; the {@code Guards} checks enforce them.
 */
public final class JwtValidators {

    /**
     * Not instantiable.
     */
    private JwtValidators() {
    }

    /**
     * Returns the checks for tokens from {@code issuer} meant for {@code audience}, timed by {@code clock}. Guards
     * every argument, then builds the lifetime check (which requires {@code exp}) on {@code clock} and combines it
     * with the issuer and audience checks.
     *
     * @param issuer    the required {@code iss}
     * @param audience  a value {@code aud} must contain
     * @param clockSkew how long after {@code exp} a token is still accepted
     * @param clock     the clock the lifetime is checked against
     * @return the combined checks
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null or blank
     */
    public static OAuth2TokenValidator<Jwt> standard(@NotBlank String issuer, @NotBlank String audience,
                                                     @NotNull Duration clockSkew, @NotNull Clock clock) {
        Guards.requireNotBlank(issuer, FIELD_ISSUER);
        Guards.requireNotBlank(audience, FIELD_AUDIENCE);
        Guards.requireNonNull(clockSkew, FIELD_CLOCK_SKEW);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        return combine(issuer, audience, lifetime(clockSkew, clock));
    }

    /**
     * Builds the lifetime check on {@code clock}, allowing {@code clockSkew} past {@code exp} and rejecting a token
     * with no {@code exp}.
     *
     * @param clockSkew how long after {@code exp} a token is still accepted
     * @param clock     the clock the lifetime is checked against
     * @return the lifetime check
     */
    private static JwtTimestampValidator lifetime(Duration clockSkew, Clock clock) {
        JwtTimestampValidator lifetime = new JwtTimestampValidator(clockSkew);
        lifetime.setClock(clock);
        lifetime.setAllowEmptyExpiryClaim(false);
        return lifetime;
    }

    /**
     * Combines {@code lifetime} with the issuer and audience checks.
     *
     * @param issuer   the required {@code iss}
     * @param audience a value {@code aud} must contain
     * @param lifetime the lifetime check
     * @return the combined checks
     */
    private static OAuth2TokenValidator<Jwt> combine(String issuer, String audience, JwtTimestampValidator lifetime) {
        return new DelegatingOAuth2TokenValidator<>(
                lifetime,
                new JwtIssuerValidator(issuer),
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD,
                        claim -> claim.contains(audience)));
    }
}
