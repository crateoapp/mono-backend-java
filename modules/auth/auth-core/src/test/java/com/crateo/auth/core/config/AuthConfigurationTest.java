package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.ISSUER;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.SELECTION_AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.SELECTION_TTL;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.AuthTestFixtures.tokens;
import static com.crateo.auth.core.constant.PasswordConstants.ARGON2_ENCODER_ID;
import static com.crateo.auth.core.constant.TokenConstants.MIN_RSA_KEY_BITS;
import static com.crateo.auth.core.constant.TokenConstants.MSG_SAME_AUDIENCE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.component.SigningKeys;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.service.SelectionTokenService;
import com.crateo.platform.contracts.id.Ids;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/**
 * Unit tests for {@code AuthConfiguration}'s beans: the Argon2 password encoder, the JWT encoder over the active key,
 * and the selection-token service, whose decoder accepts only its own audience, issuer and lifetime.
 */
class AuthConfigurationTest {

    private static final String KEY_ID = "test-key";
    private static final int MEMORY_KIB = 1024;
    private static final int ITERATIONS = 1;
    private static final int PARALLELISM = 1;
    private static final int MAX_CONCURRENT = 1;
    private static final Duration MAX_WAIT = Duration.ofSeconds(1);
    private static final String ARGON2_PREFIX = "{" + ARGON2_ENCODER_ID + "}";
    private static final String WRONG_PASSWORD = "wrong horse battery staple";
    private static final String NOT_A_TOKEN = "not.a.token";
    private static final String NOT_A_UUID = "not-a-uuid";
    private static final Duration AFTER_EXPIRY = SELECTION_TTL.plusSeconds(1);

    private static RSAKey key;

    private final AuthConfiguration authConfiguration = new AuthConfiguration();
    private final UUID userId = Ids.newId();

    /**
     * Generates the signing key, once.
     *
     * @throws JOSEException when the key cannot be generated
     */
    @BeforeAll
    static void generateKey() throws JOSEException {
        key = new RSAKeyGenerator(MIN_RSA_KEY_BITS).keyID(KEY_ID).generate();
    }

    /**
     * Verifies the password encoder writes {@code {argon2}} hashes and checks them.
     */
    @Test
    void passwordEncoderUsesArgon2() {
        PasswordEncoder passwordEncoder = authConfiguration.passwordEncoder(properties(
                new AuthProperties.Password(MEMORY_KIB, ITERATIONS, PARALLELISM, MAX_CONCURRENT, MAX_WAIT)));

        String hash = passwordEncoder.encode(PASSWORD);

        assertThat(hash).startsWith(ARGON2_PREFIX);
        assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();
        assertThat(passwordEncoder.matches(WRONG_PASSWORD, hash)).isFalse();
    }

    /**
     * Verifies a selection token issued by the service verifies back to its user.
     */
    @Test
    void selectionTokenRoundTrips() {
        SelectionTokenService selectionTokenService = selectionTokenService(CLOCK);

        IssuedToken token = selectionTokenService.issue(userId);

        assertThat(token.expiresAt()).isEqualTo(NOW.plus(SELECTION_TTL));
        assertThat(selectionTokenService.verify(token.value())).contains(userId);
    }

    /**
     * Verifies an expired selection token is refused.
     */
    @Test
    void expiredSelectionTokenIsRefused() {
        IssuedToken token = selectionTokenService(CLOCK).issue(userId);
        Clock later = Clock.fixed(NOW.plus(AFTER_EXPIRY), ZoneOffset.UTC);

        assertThat(selectionTokenService(later).verify(token.value())).isEmpty();
    }

    /**
     * Verifies a token for the access audience is refused, so an access token can't stand in for a selection token.
     */
    @Test
    void accessAudienceIsRefused() {
        String token = sign(claims(userId.toString(), AUDIENCE));

        assertThat(selectionTokenService(CLOCK).verify(token)).isEmpty();
    }

    /**
     * Verifies a token whose subject is not a UUID, and a value that is not a token, are refused.
     */
    @Test
    void malformedTokensAreRefused() {
        SelectionTokenService selectionTokenService = selectionTokenService(CLOCK);

        assertThat(selectionTokenService.verify(sign(claims(NOT_A_UUID, SELECTION_AUDIENCE)))).isEmpty();
        assertThat(selectionTokenService.verify(NOT_A_TOKEN)).isEmpty();
    }

    /**
     * Verifies startup fails when the selection audience equals the access audience.
     */
    @Test
    void refusesSameAudience() {
        AuthProperties.Tokens tokens = tokens();
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.tokens()).thenReturn(new AuthProperties.Tokens(tokens.issuer(), tokens.audience(),
                tokens.accessTtl(), tokens.refreshTtl(), tokens.selectionTtl(), tokens.refreshReuseGrace(), AUDIENCE));

        assertThatIllegalStateException()
                .isThrownBy(() -> authConfiguration.selectionTokenService(jwtSigner(), signingKeys(), CLOCK,
                        properties))
                .withMessage(String.format(MSG_SAME_AUDIENCE, AUDIENCE));
    }

    /**
     * Builds the selection-token service the way the context does, reading time from {@code clock}.
     *
     * @param clock the clock for issuing and checking expiry
     * @return the service
     */
    private SelectionTokenService selectionTokenService(Clock clock) {
        return authConfiguration.selectionTokenService(jwtSigner(), signingKeys(), clock, properties());
    }

    /**
     * Returns a signer over the bean-built JWT encoder.
     *
     * @return the signer
     */
    private JwtSigner jwtSigner() {
        SigningKeys signingKeys = signingKeys();
        JwtEncoder authJwtEncoder = authConfiguration.authJwtEncoder(signingKeys);
        return new JwtSigner(authJwtEncoder, signingKeys);
    }

    /**
     * Returns signing keys holding only the test key.
     *
     * @return the keys
     */
    private static SigningKeys signingKeys() {
        SigningKeys signingKeys = mock(SigningKeys.class);
        when(signingKeys.active()).thenReturn(key);
        when(signingKeys.publicKeys()).thenReturn(new JWKSet(key.toPublicJWK()));
        return signingKeys;
    }

    /**
     * Signs {@code claims} with the test key.
     *
     * @param claims the claims
     * @return the token
     */
    private String sign(JwtClaimsSet claims) {
        return jwtSigner().sign(claims);
    }

    /**
     * Returns otherwise valid claims for {@code subject} and {@code audience}.
     *
     * @param subject  the {@code sub} claim
     * @param audience the {@code aud} claim
     * @return the claims
     */
    private static JwtClaimsSet claims(String subject, String audience) {
        Instant expiresAt = NOW.plus(SELECTION_TTL);
        return JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(audience))
                .subject(subject)
                .issuedAt(NOW)
                .expiresAt(expiresAt)
                .build();
    }
}
