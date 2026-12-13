package com.crateo.auth.core.config;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_CORE_PACKAGE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.constant.password.PasswordConstants.ARGON2_ENCODER_ID;
import static com.crateo.auth.core.constant.password.PasswordConstants.HASH_BYTES;
import static com.crateo.auth.core.constant.password.PasswordConstants.SALT_BYTES;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_SAME_AUDIENCE;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.component.SigningKeys;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.impl.session.RefreshTokenServiceImpl;
import com.crateo.auth.core.service.impl.session.SelectionTokenServiceImpl;
import com.crateo.auth.core.service.session.RefreshTokenService;
import com.crateo.auth.core.service.session.SelectionTokenService;
import com.crateo.platform.core.web.ModuleRoutePrefix;
import com.crateo.platform.security.authentication.JwtValidators;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Wires AuthModule's route prefix and its token and password beans: the Argon2id password encoder, the JWT encoder
 * that signs with the active key, and the business-selection and refresh token services.
 *
 * <p>The selection and refresh tokens' decoders are deliberately not beans: {@code platform-security} injects the one
 * {@code JwtDecoder} by type to check access tokens, and a second one would break that wiring.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
public class AuthConfiguration {

    /**
     * Serves AuthModule's controllers under {@code /auth}.
     *
     * @return the route prefix
     */
    @Bean
    ModuleRoutePrefix authRoutePrefix() {
        return new ModuleRoutePrefix(AUTH_MODULE, AUTH_CORE_PACKAGE);
    }

    /**
     * Creates the password encoder: Argon2id at an OWASP-recommended cost (memory, iterations, parallelism from
     * {@code crateo.auth.password}). Stored hashes carry the {@code {argon2}} prefix, so a later algorithm can be
     * added beside it and old hashes still match.
     *
     * @param properties the auth settings
     * @return the encoder
     */
    @Bean
    PasswordEncoder passwordEncoder(AuthProperties properties) {
        AuthProperties.Password cost = properties.password();
        Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, cost.parallelism(),
                cost.memoryKib(), cost.iterations());
        return new DelegatingPasswordEncoder(ARGON2_ENCODER_ID, Map.of(ARGON2_ENCODER_ID, argon2));
    }

    /**
     * Creates the encoder that signs every token with the active key only; the other configured keys are published
     * for checking but never sign.
     *
     * @param signingKeys the signing keys
     * @return the encoder
     */
    @Bean
    JwtEncoder authJwtEncoder(SigningKeys signingKeys) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKeys.active())));
    }

    /**
     * Creates the business-selection token issuer and checker. Startup fails unless the access-token, selection and
     * refresh audiences all differ, since one kind of token could otherwise pass as another. A selection token must
     * pass the same checks as an access token, but against the selection audience and with no clock skew: AuthModule
     * both issues and checks it, and only {@code exp} is compared.
     *
     * @param jwtSigner   the JWT signer
     * @param signingKeys the signing keys, whose public halves check the signature
     * @param clock       the clock for issue times and expiry checks
     * @param properties  the auth settings
     * @return the selection tokens
     * @throws IllegalStateException when two audiences are equal
     */
    @Bean
    SelectionTokenService selectionTokenService(JwtSigner jwtSigner, SigningKeys signingKeys, Clock clock,
                                                AuthProperties properties) {
        AuthProperties.Tokens tokens = properties.tokens();
        requireDistinctAudiences(tokens);
        JwtDecoder decoder = decoder(signingKeys,
                JwtValidators.standard(tokens.issuer(), tokens.selectionAudience(), Duration.ZERO, clock));
        return new SelectionTokenServiceImpl(jwtSigner, decoder, clock, properties);
    }

    /**
     * Creates the refresh token issuer, rotator and revoker. Startup fails unless the three audiences all differ, as
     * for {@code selectionTokenService}. Its decoder checks the signature, issuer and refresh audience but not the
     * lifetime: the token's row decides expiry, so an expired token is still known as genuine and audited with its
     * owner.
     *
     * @param clock            the clock for issue, expiry and rotation times
     * @param jwtSigner        the JWT signer
     * @param signingKeys      the signing keys, whose public halves check the signature
     * @param properties       the auth settings
     * @param refreshTokenRepo the refresh-token rows
     * @return the refresh tokens
     * @throws IllegalStateException when two audiences are equal
     */
    @Bean
    RefreshTokenService refreshTokenService(
            Clock clock,
            JwtSigner jwtSigner,
            SigningKeys signingKeys,
            AuthProperties properties,
            RefreshTokenRepo refreshTokenRepo
    ) {
        AuthProperties.Tokens tokens = properties.tokens();
        requireDistinctAudiences(tokens);
        JwtDecoder decoder = decoder(signingKeys,
                JwtValidators.issuerAndAudience(tokens.issuer(), tokens.refreshAudience()));
        return new RefreshTokenServiceImpl(clock, decoder, jwtSigner, properties, refreshTokenRepo);
    }

    /**
     * Checks that the access-token, selection and refresh audiences all differ.
     *
     * @param tokens the token settings
     * @throws IllegalStateException when two audiences are equal
     */
    private static void requireDistinctAudiences(AuthProperties.Tokens tokens) {
        List<String> audiences = List.of(tokens.audience(), tokens.selectionAudience(), tokens.refreshAudience());
        if (audiences.stream().distinct().count() < audiences.size()) {
            throw new IllegalStateException(String.format(MSG_SAME_AUDIENCE,
                    tokens.audience(), tokens.selectionAudience(), tokens.refreshAudience()));
        }
    }

    /**
     * Builds a decoder that checks the signature against every published key, then {@code validator}. Not a bean, so
     * it never competes with {@code platform-security}'s {@code JwtDecoder}.
     *
     * @param signingKeys the signing keys, whose public halves check the signature
     * @param validator   the claim checks after the signature
     * @return the decoder
     */
    private static JwtDecoder decoder(SigningKeys signingKeys, OAuth2TokenValidator<Jwt> validator) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<>(signingKeys.publicKeys()))
                .build();
        decoder.setJwtValidator(validator);
        return decoder;
    }
}
