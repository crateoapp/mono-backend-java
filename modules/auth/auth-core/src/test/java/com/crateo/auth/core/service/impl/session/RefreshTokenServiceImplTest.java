package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.AuthTestFixtures.AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.ISSUER;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.REUSE_GRACE;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.auth.core.constant.session.TokenConstants.MIN_RSA_KEY_BITS;
import static com.crateo.auth.core.constant.session.TokenConstants.MSG_ACCESS_OWNER_MISMATCH;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.component.SigningKeys;
import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.Rotation.Rejected;
import com.crateo.auth.core.model.session.Rotation.Rotated;
import com.crateo.auth.core.model.session.Rotation;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.util.Sha256;
import com.crateo.platform.security.authentication.JwtValidators;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Unit tests for {@code RefreshTokenServiceImpl} over a stubbed {@code RefreshTokenRepo}, a fixed clock and a real
 * RS256 key: issuing signed refresh JWTs, reading their owner (and refusing anything that isn't a genuine refresh
 * token), every refusal of a rotation (with or without revoking the family), a successful rotation, and revocation.
 */
class RefreshTokenServiceImplTest {

    private static final String KEY_ID = "test-key";
    private static final String OTHER_KEY_ID = "other-key";
    private static final String TOKEN = "refresh-token";
    private static final String NOT_A_TOKEN = "not.a.token";
    private static final String NOT_A_UUID = "not-a-uuid";
    private static final String BLANK = " ";
    private static final String OTHER_ISSUER = "https://evil.example";
    private static final UUID USER_ID = Ids.newId();
    private static final UUID BUSINESS_ID = Ids.newId();
    private static final Duration ONE_SECOND = Duration.ofSeconds(1);
    private static final int REVOKED_ROWS = 2;

    private static RSAKey key;
    private static RSAKey otherKey;

    private final RefreshTokenRepo refreshTokenRepo = mock(RefreshTokenRepo.class);
    private final JwtDecoder decoder = decoder();
    private final RefreshTokenServiceImpl refreshTokenService =
            new RefreshTokenServiceImpl(CLOCK, decoder, jwtSigner(key), properties(), refreshTokenRepo);

    private final UUID familyId = Ids.newId();
    private final TenantId tenantId = TenantId.of(BUSINESS_ID);
    private final TokenOwner owner = new TokenOwner(USER_ID, tenantId);
    private final SessionAccess access =
            new SessionAccess(USER_ID, tenantId, Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, identity());

    /**
     * Generates the signing key and a second key the service does not trust, once.
     *
     * @throws JOSEException when a key cannot be generated
     */
    @BeforeAll
    static void generateKeys() throws JOSEException {
        key = new RSAKeyGenerator(MIN_RSA_KEY_BITS).keyID(KEY_ID).generate();
        otherKey = new RSAKeyGenerator(MIN_RSA_KEY_BITS).keyID(OTHER_KEY_ID).generate();
    }

    /**
     * Returns each change to genuine refresh claims that {@code owner} must refuse.
     *
     * @return the arguments
     */
    static Stream<Arguments> refusedClaims() {
        return Stream.of(
                Arguments.of("access audience", change(claims -> claims.audience(List.of(AUDIENCE)))),
                Arguments.of("other issuer", change(claims -> claims.issuer(OTHER_ISSUER))),
                Arguments.of("no subject", change(claims -> claims.claims(all -> all.remove(JwtClaimNames.SUB)))),
                Arguments.of("blank subject", change(claims -> claims.subject(BLANK))),
                Arguments.of("subject not a UUID", change(claims -> claims.subject(NOT_A_UUID))),
                Arguments.of("no business", change(claims -> claims.claims(all -> all.remove(CLAIM_BUSINESS_ID)))),
                Arguments.of("blank business", change(claims -> claims.claim(CLAIM_BUSINESS_ID, BLANK))),
                Arguments.of("business not a UUID", change(claims -> claims.claim(CLAIM_BUSINESS_ID, NOT_A_UUID))));
    }

    /**
     * Verifies {@code issue} starts a new family and stores only the hash of a signed refresh JWT, for the tenant's
     * business, valid for the refresh lifetime.
     */
    @Test
    void issueStoresHashOfSignedToken() {
        IssuedToken issued = refreshTokenService.issue(USER_ID, tenantId);

        RefreshToken stored = savedToken();
        Jwt jwt = decoder.decode(issued.value());
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(REFRESH_TTL));
        assertThat(stored.getTokenHash()).isEqualTo(Sha256.digest(issued.value()));
        assertThat(stored.owner()).isEqualTo(owner);
        assertThat(stored.getCreatedAt()).isEqualTo(NOW);
        assertThat(stored.getExpiresAt()).isEqualTo(NOW.plus(REFRESH_TTL));
        assertThat(jwt.getAudience()).containsExactly(REFRESH_AUDIENCE);
        assertThat(jwt.getSubject()).isEqualTo(USER_ID.toString());
        assertThat(jwt.getClaimAsString(CLAIM_BUSINESS_ID)).isEqualTo(BUSINESS_ID.toString());
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(REFRESH_TTL));
        assertThat(jwt.getId()).isNotBlank();
    }

    /**
     * Verifies two tokens issued at the same instant for the same owner still differ, by their {@code jti}.
     */
    @Test
    void issueGivesEachTokenItsOwnId() {
        String first = refreshTokenService.issue(USER_ID, tenantId).value();
        String second = refreshTokenService.issue(USER_ID, tenantId).value();

        assertThat(first).isNotEqualTo(second);
        assertThat(decoder.decode(first).getId()).isNotEqualTo(decoder.decode(second).getId());
    }

    /**
     * Verifies {@code owner} reads an issued token's owner without touching the repository.
     */
    @Test
    void ownerReadsIssuedToken() {
        String token = refreshTokenService.issue(USER_ID, tenantId).value();

        assertThat(refreshTokenService.owner(token)).contains(owner);
        verify(refreshTokenRepo, never()).findByTokenHash(any());
    }

    /**
     * Verifies {@code owner} still reads an expired token, since the rotation checks expiry against the row.
     */
    @Test
    void ownerIgnoresExpiry() {
        String token = sign(key, genuineClaims().issuedAt(NOW.minus(REFRESH_TTL)).expiresAt(NOW.minus(ONE_SECOND)));

        assertThat(refreshTokenService.owner(token)).contains(owner);
    }

    /**
     * Verifies {@code owner} refuses claims that are not those of a genuine refresh token.
     *
     * @param name   the case's name
     * @param change the change to genuine claims
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedClaims")
    void ownerRefusesWrongClaims(String name, UnaryOperator<JwtClaimsSet.Builder> change) {
        assertThat(refreshTokenService.owner(sign(key, change.apply(genuineClaims())))).isEmpty();
    }

    /**
     * Verifies {@code owner} refuses a token signed by another key, and text that is not a JWT.
     */
    @Test
    void ownerRefusesUnsignedOrMalformedToken() {
        assertThat(refreshTokenService.owner(sign(otherKey, genuineClaims()))).isEmpty();
        assertThat(refreshTokenService.owner(NOT_A_TOKEN)).isEmpty();
        verifyNoInteractions(refreshTokenRepo);
    }

    /**
     * Verifies an unknown token is refused as {@code TOKEN_UNKNOWN}, with no owner.
     */
    @Test
    void rotateRefusesUnknownToken() {
        when(refreshTokenRepo.findByTokenHash(aryEq(Sha256.digest(TOKEN)))).thenReturn(Optional.empty());

        assertThat(refreshTokenService.rotate(TOKEN, access)).isEqualTo(new Rejected(AuditOutcome.TOKEN_UNKNOWN, null));
    }

    /**
     * Verifies a token of a revoked family is refused as {@code TOKEN_REVOKED}.
     */
    @Test
    void rotateRefusesRevokedToken() {
        RefreshToken revoked = mock(RefreshToken.class);
        when(revoked.isRevoked()).thenReturn(true);
        when(revoked.owner()).thenReturn(owner);
        found(revoked);

        assertThat(refreshTokenService.rotate(TOKEN, access))
                .isEqualTo(new Rejected(AuditOutcome.TOKEN_REVOKED, owner));
        verify(refreshTokenRepo, never()).revokeFamily(any(), any());
    }

    /**
     * Verifies a token used again within the grace period is refused as a client retry, keeping its family.
     */
    @Test
    void rotateRefusesRetryWithinGrace() {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        current.markRotated(NOW.minus(REUSE_GRACE));
        found(current);

        assertThat(refreshTokenService.rotate(TOKEN, access))
                .isEqualTo(new Rejected(AuditOutcome.TOKEN_RETRIED, owner));
        verify(refreshTokenRepo, never()).revokeFamily(any(), any());
    }

    /**
     * Verifies a token used again after the grace period is treated as copied: the family is revoked.
     */
    @Test
    void rotateRevokesFamilyOnReuse() {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        current.markRotated(NOW.minus(REUSE_GRACE).minus(ONE_SECOND));
        found(current);
        when(refreshTokenRepo.revokeFamily(familyId, NOW)).thenReturn(REVOKED_ROWS);

        assertThat(refreshTokenService.rotate(TOKEN, access))
                .isEqualTo(new Rejected(AuditOutcome.TOKEN_REUSED, owner));
        verify(refreshTokenRepo).revokeFamily(familyId, NOW);
    }

    /**
     * Verifies a token past its expiry is refused as {@code TOKEN_EXPIRED}.
     */
    @Test
    void rotateRefusesExpiredToken() {
        found(token(NOW));

        assertThat(refreshTokenService.rotate(TOKEN, access))
                .isEqualTo(new Rejected(AuditOutcome.TOKEN_EXPIRED, owner));
        verify(refreshTokenRepo, never()).revokeFamily(any(), any());
    }

    /**
     * Verifies a user with no access left (a {@code null} {@code access}) gets the family revoked and the token
     * refused, without rotating it.
     */
    @Test
    void rotateRevokesFamilyWithoutAccess() {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        found(current);

        Rotation rotation = refreshTokenService.rotate(TOKEN, null);

        assertThat(rotation).isEqualTo(new Rejected(AuditOutcome.NO_ACTIVE_MEMBERSHIP, owner));
        verify(refreshTokenRepo).revokeFamily(familyId, NOW);
        assertThat(current.isRotated()).isFalse();
    }

    /**
     * Verifies {@code access} for another user or another business than the token's row is refused, without
     * rotating the token or issuing another.
     *
     * @param name          the case's name
     * @param foreignAccess the access read for someone else
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("foreignAccess")
    void rotateRefusesAccessOfAnotherOwner(String name, SessionAccess foreignAccess) {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        found(current);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> refreshTokenService.rotate(TOKEN, foreignAccess))
                .withMessage(String.format(MSG_ACCESS_OWNER_MISMATCH,
                        foreignAccess.userId(), foreignAccess.tenantId().value()));
        assertThat(current.isRotated()).isFalse();
        verify(refreshTokenRepo, never()).save(any());
    }

    /**
     * Returns access read for another user, and for another business, than the test's owner.
     *
     * @return the arguments
     */
    static Stream<Arguments> foreignAccess() {
        Map<String, Role> acl = Map.of(ALL_LOCATIONS, Role.OWNER);
        TenantId otherTenant = TenantId.of(Ids.newId());
        return Stream.of(
                Arguments.of("other user",
                        new SessionAccess(Ids.newId(), TenantId.of(BUSINESS_ID), acl, AUTH_VERSION, identity())),
                Arguments.of("other business", new SessionAccess(USER_ID, otherTenant, acl, AUTH_VERSION, identity())));
    }

    /**
     * Verifies a valid token is marked rotated and exchanged for the next signed token of the same family, with the
     * session's current access.
     */
    @Test
    void rotateIssuesNextTokenInFamily() {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        found(current);

        Rotation rotation = refreshTokenService.rotate(TOKEN, access);

        RefreshToken next = savedToken();
        assertThat(current.getRotatedAt()).isEqualTo(NOW);
        assertThat(next.getFamilyId()).isEqualTo(familyId);
        assertThat(next.owner()).isEqualTo(owner);
        assertThat(rotation).isInstanceOfSatisfying(Rotated.class, rotated -> {
            assertThat(rotated.access()).isEqualTo(access);
            assertThat(next.getTokenHash()).isEqualTo(Sha256.digest(rotated.refresh().value()));
            assertThat(refreshTokenService.owner(rotated.refresh().value())).contains(owner);
        });
    }

    /**
     * Verifies {@code revoke} revokes a known token's family and returns its owner.
     */
    @Test
    void revokeRevokesFamilyOfKnownToken() {
        found(token(NOW.plus(REFRESH_TTL)));

        assertThat(refreshTokenService.revoke(TOKEN)).contains(owner);
        verify(refreshTokenRepo).revokeFamily(familyId, NOW);
    }

    /**
     * Verifies {@code revoke} of an unknown token does nothing and returns no owner.
     */
    @Test
    void revokeIgnoresUnknownToken() {
        when(refreshTokenRepo.findByTokenHash(aryEq(Sha256.digest(TOKEN)))).thenReturn(Optional.empty());

        assertThat(refreshTokenService.revoke(TOKEN)).isEmpty();
        verify(refreshTokenRepo, never()).revokeFamily(any(), any());
    }

    /**
     * Returns an unused token of {@code familyId} for the test's owner, issued one refresh lifetime ago.
     *
     * @param expiresAt when the token stops being accepted
     * @return the token row
     */
    private RefreshToken token(Instant expiresAt) {
        return new RefreshToken(Ids.newId(), familyId, USER_ID, BUSINESS_ID, Sha256.digest(TOKEN),
                NOW.minus(REFRESH_TTL), expiresAt);
    }

    /**
     * Stubs {@code current} as the row found for {@code TOKEN}'s hash.
     *
     * @param current the row
     */
    private void found(RefreshToken current) {
        when(refreshTokenRepo.findByTokenHash(aryEq(Sha256.digest(TOKEN)))).thenReturn(Optional.of(current));
    }

    /**
     * Returns the one token row saved.
     *
     * @return the saved row
     */
    private RefreshToken savedToken() {
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepo).save(saved.capture());
        return saved.getValue();
    }

    /**
     * Returns the claims {@code issue} writes for the test's owner, as a builder to adjust per test.
     *
     * @return the builder
     */
    private static JwtClaimsSet.Builder genuineClaims() {
        return JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(REFRESH_AUDIENCE))
                .subject(USER_ID.toString())
                .claim(CLAIM_BUSINESS_ID, BUSINESS_ID.toString())
                .issuedAt(NOW)
                .expiresAt(NOW.plus(REFRESH_TTL))
                .id(Ids.newId().toString());
    }

    /**
     * Signs {@code claims} with {@code signingKey}.
     *
     * @param signingKey the key
     * @param claims     the claims
     * @return the token
     */
    private static String sign(RSAKey signingKey, JwtClaimsSet.Builder claims) {
        return jwtSigner(signingKey).sign(claims.build());
    }

    /**
     * Returns a signer over {@code signingKey}.
     *
     * @param signingKey the key
     * @return the signer
     */
    private static JwtSigner jwtSigner(RSAKey signingKey) {
        SigningKeys signingKeys = mock(SigningKeys.class);
        when(signingKeys.active()).thenReturn(signingKey);
        return new JwtSigner(new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey))), signingKeys);
    }

    /**
     * Returns the decoder {@code AuthConfiguration} builds for refresh tokens: the test key's signature, the issuer
     * and the refresh audience, no lifetime check.
     *
     * @return the decoder
     */
    private static JwtDecoder decoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<>(new JWKSet(key.toPublicJWK())))
                .build();
        decoder.setJwtValidator(JwtValidators.issuerAndAudience(ISSUER, REFRESH_AUDIENCE));
        return decoder;
    }

    /**
     * Returns {@code change} typed for a {@code MethodSource} argument.
     *
     * @param change the change to genuine claims
     * @return the same change
     */
    private static UnaryOperator<JwtClaimsSet.Builder> change(UnaryOperator<JwtClaimsSet.Builder> change) {
        return change;
    }
}
