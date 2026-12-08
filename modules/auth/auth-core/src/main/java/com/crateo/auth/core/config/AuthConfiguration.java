package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.PasswordConstants.ARGON2_ENCODER_ID;
import static com.crateo.auth.core.constant.PasswordConstants.HASH_BYTES;
import static com.crateo.auth.core.constant.PasswordConstants.SALT_BYTES;
import static com.crateo.auth.core.constant.TokenConstants.MSG_SAME_AUDIENCE;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.component.SigningKeys;
import com.crateo.auth.core.service.SelectionTokenService;
import com.crateo.auth.core.service.impl.SelectionTokenServiceImpl;
import com.crateo.platform.security.authentication.JwtValidators;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Wires AuthModule's token and password beans: the Argon2id password encoder, the JWT encoder that signs with the
 * active key, and the business-selection token checker.
 *
 * <p>The selection tokens' decoder is deliberately not a bean: {@code platform-security} injects the one
 * {@code JwtDecoder} by type to check access tokens, and a second one would break that wiring.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
public class AuthConfiguration {

    /**
     * Creates the password encoder: Argon2id with Keycloak's default cost (memory, iterations, parallelism from
     * {@code crateo.auth.password}). Stored hashes carry the {@code {argon2}} prefix, so a later algorithm can be
     * added beside it and old hashes still match.
     *
     * @param properties the auth settings
     * @return the encoder
     */
    @Bean
    PasswordEncoder passwordEncoder(@NotNull AuthProperties properties) {
        AuthProperties.Password cost = properties.password();
        Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, cost.parallelism(),
                cost.memoryKib(), cost.iterations());
        return new DelegatingPasswordEncoder(ARGON2_ENCODER_ID, Map.of(ARGON2_ENCODER_ID, argon2));
    }

    /**
     * Creates the encoder that signs every token with the active key only; the other configured keys are published
     * for checking but never sign.
     *
     * @param keys the signing keys
     * @return the encoder
     */
    @Bean
    JwtEncoder authJwtEncoder(@NotNull SigningKeys keys) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(keys.active())));
    }

    /**
     * Creates the business-selection token issuer and checker. Startup fails when the selection audience equals the
     * access-token audience, since a selection token could then pass as an access token. A selection token must pass
     * the same checks as an access token, but against the selection audience and with no clock skew: AuthModule both
     * issues and checks it, and only {@code exp} is compared.
     *
     * @param signer     the JWT signer
     * @param keys       the signing keys, whose public halves check the signature
     * @param clock      the clock for issue times and expiry checks
     * @param properties the auth settings
     * @return the selection tokens
     * @throws IllegalStateException when the two audiences are equal
     */
    @Bean
    SelectionTokenService selectionTokens(@NotNull JwtSigner signer, @NotNull SigningKeys keys, @NotNull Clock clock,
                                          @NotNull AuthProperties properties) {
        AuthProperties.Tokens tokens = properties.tokens();
        if (tokens.selectionAudience().equals(tokens.audience())) {
            throw new IllegalStateException(String.format(MSG_SAME_AUDIENCE, tokens.audience()));
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<>(keys.publicKeys())).build();
        decoder.setJwtValidator(JwtValidators.standard(tokens.issuer(), tokens.selectionAudience(), Duration.ZERO,
                clock));
        return new SelectionTokenServiceImpl(signer, decoder, clock, properties);
    }
}
