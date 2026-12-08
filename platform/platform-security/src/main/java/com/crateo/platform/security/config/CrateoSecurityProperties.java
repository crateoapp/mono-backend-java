package com.crateo.platform.security.config;

import static com.crateo.platform.security.SecurityConstants.DEFAULT_CLOCK_SKEW;
import static com.crateo.platform.security.SecurityConstants.DEFAULT_JWK_SET_TIMEOUT;
import static com.crateo.platform.security.SecurityConstants.DEFAULT_REVOCATION_ENABLED;
import static com.crateo.platform.security.SecurityConstants.DEFAULT_REVOCATION_TIMEOUT;
import static com.crateo.platform.security.SecurityConstants.SECURITY_PROPERTIES_PREFIX;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The security settings, bound from {@code crateo.security}. Validated at startup, so a missing value stops the app
 * instead of leaving an endpoint open or every token rejected.
 *
 * @param jwt         how access tokens are checked
 * @param publicPaths the path patterns open without a token, e.g. {@code /api/v1/auth/public/**}; a token sent to
 *                    them is ignored, so an expired one never blocks sign-in or refresh
 * @param cors        which browser origins may call the API
 * @param revocation  the immediate-revocation check; on unless turned off
 */
@Validated
@ConfigurationProperties(prefix = SECURITY_PROPERTIES_PREFIX)
public record CrateoSecurityProperties(
        @Valid @NotNull JwtSettings jwt,
        @NotEmpty List<@NotBlank String> publicPaths,
        @DefaultValue @Valid @NotNull Cors cors,
        @DefaultValue @Valid @NotNull Revocation revocation
) {

    /**
     * How access tokens are checked.
     *
     * @param jwkSetUri     AuthModule's public keys (JWKS), e.g.
     *                      {@code http://localhost:8090/api/v1/auth/public/.well-known/jwks.json}
     * @param issuer        the required {@code iss} claim
     * @param audience      the value the {@code aud} claim must contain
     * @param clockSkew     how far a token's {@code exp} and {@code nbf} may be off from this server's clock
     * @param jwkSetTimeout connect and read timeout for fetching the public keys, so a slow AuthModule can't hang
     *                      requests
     */
    public record JwtSettings(
            @NotNull URI jwkSetUri,
            @NotBlank String issuer,
            @NotBlank String audience,
            @DefaultValue(DEFAULT_CLOCK_SKEW) @NotNull Duration clockSkew,
            @DefaultValue(DEFAULT_JWK_SET_TIMEOUT) @NotNull Duration jwkSetTimeout
    ) {
    }

    /**
     * Which browser origins may call the API. The mobile app is not a browser and needs none.
     *
     * @param allowedOrigins the web app's origins, e.g. {@code https://app.crateo.ng}; empty refuses every
     *                       cross-origin call
     */
    public record Cors(@DefaultValue @NotNull List<@NotBlank String> allowedOrigins) {
    }

    /**
     * The immediate-revocation check against AuthModule's authorization version in Redis.
     *
     * @param enabled {@code false} skips the check, leaving revocation to the 15-minute token lifetime
     * @param timeout how long the check waits for Redis before accepting the token, so a slow Redis can't stall
     *                requests; set as the Redis client's command timeout, so for now it applies to every Redis call
     */
    public record Revocation(
            @DefaultValue(DEFAULT_REVOCATION_ENABLED) boolean enabled,
            @DefaultValue(DEFAULT_REVOCATION_TIMEOUT) @NotNull Duration timeout
    ) {
    }
}
