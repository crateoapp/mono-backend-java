package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.AuthTestFixtures.ACCESS_TTL;
import static com.crateo.auth.core.AuthTestFixtures.AUDIENCE;
import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.ISSUER;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.component.SigningKeys;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.AuthVersionCheck;
import com.crateo.platform.security.authentication.CrateoAuthentication;
import com.crateo.platform.security.authentication.CrateoJwtConverter;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.jwt.JoseHeaderNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Round-trip tests for {@code AccessTokenServiceImpl}: a token signed with a throwaway RSA key, decoded and read back
 * by {@code CrateoJwtConverter}, carries the same user, business, roles, authorization version, names and email.
 */
class AccessTokenServiceImplTest {

    private static final int RSA_KEY_SIZE = 2048;
    private static final String KEY_ID = "test-key";

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID locationId = Ids.newId();
    private final Map<String, Role> acl = Map.of(ALL_LOCATIONS, Role.OWNER, locationId.toString(), Role.SALES);
    private final SessionAccess access =
            new SessionAccess(userId, TenantId.of(businessId), acl, AUTH_VERSION, identity());

    private RSAKey key;
    private AccessTokenServiceImpl accessTokenService;

    /**
     * Builds the service over a real Nimbus encoder holding a fresh RSA key.
     *
     * @throws JOSEException when the key cannot be generated
     */
    @BeforeEach
    void setUp() throws JOSEException {
        key = new RSAKeyGenerator(RSA_KEY_SIZE).keyID(KEY_ID).generate();
        SigningKeys signingKeys = mock(SigningKeys.class);
        when(signingKeys.active()).thenReturn(key);
        JwtSigner jwtSigner = new JwtSigner(new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key))), signingKeys);
        accessTokenService = new AccessTokenServiceImpl(jwtSigner, CLOCK, properties());
    }

    /**
     * Verifies the standard claims: issuer, audience, subject, and the access lifetime from the clock.
     *
     * @throws JOSEException when the public key cannot be read
     */
    @Test
    void issueSetsStandardClaims() throws JOSEException {
        IssuedToken token = accessTokenService.issue(access);

        Jwt jwt = decode(token);
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(ACCESS_TTL));
        assertThat(jwt.getIssuer()).hasToString(ISSUER);
        assertThat(jwt.getAudience()).isEqualTo(List.of(AUDIENCE));
        assertThat(jwt.getSubject()).isEqualTo(userId.toString());
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(ACCESS_TTL));
        assertThat(jwt.getId()).isNotBlank();
        assertThat(jwt.getHeaders()).containsEntry(JoseHeaderNames.KID, KEY_ID);
    }

    /**
     * Verifies {@code bid} is the bare business ID and {@code av} the authorization version.
     *
     * @throws JOSEException when the public key cannot be read
     */
    @Test
    void issueSetsCrateoClaims() throws JOSEException {
        Jwt jwt = decode(accessTokenService.issue(access));

        assertThat(jwt.getClaimAsString(CLAIM_BUSINESS_ID)).isEqualTo(businessId.toString());
        assertThat(jwt.<Long>getClaim(CLAIM_AUTH_VERSION)).isEqualTo(AUTH_VERSION);
    }

    /**
     * Verifies the names and email go out as OIDC claims, and {@code middle_name} is left out when the user has no
     * other names.
     *
     * @throws JOSEException when the public key cannot be read
     */
    @Test
    void issueSetsIdentityClaimsWithoutMiddleName() throws JOSEException {
        Jwt jwt = decode(accessTokenService.issue(access));

        assertThat(jwt.getClaimAsString(StandardClaimNames.GIVEN_NAME)).isEqualTo(FIRST_NAME);
        assertThat(jwt.getClaimAsString(StandardClaimNames.FAMILY_NAME)).isEqualTo(LAST_NAME);
        assertThat(jwt.getClaimAsString(StandardClaimNames.EMAIL)).isEqualTo(EMAIL);
        assertThat(jwt.hasClaim(StandardClaimNames.MIDDLE_NAME)).isFalse();
    }

    /**
     * Verifies other names go out as {@code middle_name}.
     *
     * @throws JOSEException when the public key cannot be read
     */
    @Test
    void issueSetsMiddleNameWhenPresent() throws JOSEException {
        SessionAccess named = new SessionAccess(userId, TenantId.of(businessId), acl, AUTH_VERSION,
                new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL));

        Jwt jwt = decode(accessTokenService.issue(named));

        assertThat(jwt.getClaimAsString(StandardClaimNames.MIDDLE_NAME)).isEqualTo(OTHER_NAMES);
    }

    /**
     * Verifies the {@code acl} claim, written from {@code Role} values, reads back through
     * {@code CrateoJwtConverter} as the same roles per location, and the whole principal matches the session.
     *
     * @throws JOSEException when the public key cannot be read
     */
    @Test
    void issuedTokenReadsBackAsSamePrincipal() throws JOSEException {
        Jwt jwt = decode(accessTokenService.issue(access));
        CrateoJwtConverter converter = new CrateoJwtConverter(mock(AuthVersionCheck.class));

        CrateoAuthentication authentication = (CrateoAuthentication) converter.convert(jwt);

        assertThat(authentication.crateoPrincipal()).isEqualTo(new CrateoPrincipal(userId, TenantId.of(businessId),
                acl, AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL));
    }

    /**
     * Decodes {@code token} with the key's public half, without time checks, since the clock is fixed.
     *
     * @param token the issued token
     * @return the decoded token
     * @throws JOSEException when the public key cannot be read
     */
    private Jwt decode(IssuedToken token) throws JOSEException {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build();
        decoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        return decoder.decode(token.value());
    }
}
