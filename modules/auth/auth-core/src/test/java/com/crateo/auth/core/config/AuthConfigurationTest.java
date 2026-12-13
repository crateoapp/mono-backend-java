package com.crateo.auth.core.config;

import static com.crateo.auth.core.AuthTestFixtures.AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.ISSUER;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.SELECTION_AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.SELECTION_TTL;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.AuthTestFixtures.tokens;
import static com.crateo.auth.core.constant.password.PasswordConstants.ARGON2_ENCODER_ID;
import static com.crateo.auth.core.constant.session.TokenConstants.MIN_RSA_KEY_BITS;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_SAME_AUDIENCE;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.component.SigningKeys;
import com.crateo.auth.core.controller.AuthController;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.session.RefreshTokenService;
import com.crateo.auth.core.service.session.SelectionTokenService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.web.ModuleRoutePrefix;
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
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/**
 * Unit tests for {@code AuthConfiguration}'s beans: the route prefix, the Argon2 password encoder, the JWT encoder
 * over the active key,
 * the selection-token service, whose decoder accepts only its own audience, issuer and lifetime, and the
 * refresh-token service, whose decoder accepts only its own audience and issuer and leaves expiry to the token's row.
 * Building either token service fails when two of the three audiences are equal.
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
    private static final String OTHER_ISSUER = "https://evil.example";
    private static final TenantId TENANT = TenantId.of(Ids.newId());
    /** The gateway routes {@code /auth/**} to this module, so the prefix is a contract. */
    private static final String AUTH_ROUTE_PREFIX = "/auth";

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
     * Verifies the module's routes are served under {@code /auth}, with the controllers inside the prefixed package.
     */
    @Test
    void routePrefixCoversControllers() {
        ModuleRoutePrefix moduleRoutePrefix = authConfiguration.authRoutePrefix();

        assertThat(moduleRoutePrefix.prefix()).isEqualTo(AUTH_ROUTE_PREFIX);
        assertThat(AuthController.class.getPackageName()).startsWith(moduleRoutePrefix.basePackage());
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
     * Verifies a refresh token is refused as a selection token, so the two can't stand in for each other.
     */
    @Test
    void refreshAudienceIsRefusedAsSelection() {
        assertThat(selectionTokenService(CLOCK).verify(sign(claims(userId.toString(), REFRESH_AUDIENCE)))).isEmpty();
    }

    /**
     * Verifies a refresh token issued by the service is read back to its owner by the bean's decoder.
     */
    @Test
    void refreshTokenRoundTrips() {
        RefreshTokenService refreshTokenService = refreshTokenService(CLOCK);

        IssuedToken token = refreshTokenService.issue(userId, TENANT);

        assertThat(refreshTokenService.owner(token.value())).contains(new TokenOwner(userId, TENANT));
    }

    /**
     * Verifies the refresh decoder does not check the lifetime: an expired refresh token still names its owner, so
     * the rotation can refuse it as {@code TOKEN_EXPIRED} against its row.
     */
    @Test
    void expiredRefreshTokenKeepsItsOwner() {
        IssuedToken token = refreshTokenService(CLOCK).issue(userId, TENANT);
        Clock later = Clock.fixed(NOW.plus(REFRESH_TTL).plus(AFTER_EXPIRY), ZoneOffset.UTC);

        assertThat(refreshTokenService(later).owner(token.value())).contains(new TokenOwner(userId, TENANT));
    }

    /**
     * Verifies tokens for the access or selection audience are refused as refresh tokens.
     *
     * @param audience the token's audience
     */
    @ParameterizedTest
    @ValueSource(strings = {AUDIENCE, SELECTION_AUDIENCE})
    void otherAudiencesAreRefusedAsRefresh(String audience) {
        assertThat(refreshTokenService(CLOCK).owner(sign(claims(userId.toString(), audience)))).isEmpty();
    }

    /**
     * Verifies a refresh token from another issuer is refused.
     */
    @Test
    void otherIssuerIsRefusedAsRefresh() {
        JwtClaimsSet claims = JwtClaimsSet.from(claims(userId.toString(), REFRESH_AUDIENCE))
                .issuer(OTHER_ISSUER)
                .build();

        assertThat(refreshTokenService(CLOCK).owner(sign(claims))).isEmpty();
    }

    /**
     * Returns token settings where two of the three audiences are equal.
     *
     * @return the arguments
     */
    static Stream<AuthProperties.Tokens> sharedAudiences() {
        return Stream.of(
                withAudiences(AUDIENCE, AUDIENCE, REFRESH_AUDIENCE),
                withAudiences(AUDIENCE, SELECTION_AUDIENCE, AUDIENCE),
                withAudiences(AUDIENCE, SELECTION_AUDIENCE, SELECTION_AUDIENCE));
    }

    /**
     * Verifies startup fails, building either token service, when two of the three audiences are equal.
     *
     * @param tokens the settings
     */
    @ParameterizedTest
    @MethodSource("sharedAudiences")
    void refusesSharedAudience(AuthProperties.Tokens tokens) {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.tokens()).thenReturn(tokens);
        String message = String.format(MSG_SAME_AUDIENCE,
                tokens.audience(), tokens.selectionAudience(), tokens.refreshAudience());

        assertThatIllegalStateException()
                .isThrownBy(() -> authConfiguration.selectionTokenService(jwtSigner(), signingKeys(), CLOCK,
                        properties))
                .withMessage(message);
        assertThatIllegalStateException()
                .isThrownBy(() -> authConfiguration.refreshTokenService(CLOCK, jwtSigner(), signingKeys(), properties,
                        mock(RefreshTokenRepo.class)))
                .withMessage(message);
    }

    /**
     * Returns the test token settings with the given audiences.
     *
     * @param audience          the access-token audience
     * @param selectionAudience the business-selection audience
     * @param refreshAudience   the refresh audience
     * @return the settings
     */
    private static AuthProperties.Tokens withAudiences(String audience, String selectionAudience,
                                                       String refreshAudience) {
        AuthProperties.Tokens tokens = tokens();
        return new AuthProperties.Tokens(tokens.issuer(), audience, tokens.accessTtl(), tokens.refreshTtl(),
                tokens.selectionTtl(), tokens.refreshReuseGrace(), selectionAudience, refreshAudience);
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
     * Builds the refresh-token service the way the context does, over a repository whose {@code save} does nothing.
     *
     * @param clock the clock for issue times
     * @return the service
     */
    private RefreshTokenService refreshTokenService(Clock clock) {
        return authConfiguration.refreshTokenService(clock, jwtSigner(), signingKeys(), properties(),
                mock(RefreshTokenRepo.class));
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
     * Returns otherwise valid claims for {@code subject} and {@code audience}, with a {@code bid}, so a refresh
     * decoder refuses them only for the reason a test sets up.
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
                .claim(CLAIM_BUSINESS_ID, TENANT.value().toString())
                .issuedAt(NOW)
                .expiresAt(expiresAt)
                .build();
    }
}
