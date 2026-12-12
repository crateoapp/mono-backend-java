package com.crateo.platform.security.testsupport;

import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;
import static com.crateo.platform.security.testsupport.SecurityFixtures.EMAIL;
import static com.crateo.platform.security.testsupport.SecurityFixtures.FIRST_NAME;
import static com.crateo.platform.security.testsupport.SecurityFixtures.LAST_NAME;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.AUDIENCE;
import static com.crateo.platform.security.testsupport.SecurityTestConstants.ISSUER;

import com.crateo.platform.contracts.security.Role;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;

/**
 * Signs access tokens the way AuthModule will: RS256 with a {@code kid}, and the Crateo claims. Also serves as the
 * test's "AuthModule" key: {@code jwks()} is what the JWKS endpoint returns.
 */
public final class TestTokens {

    private static final int RSA_KEY_SIZE = 2048;
    private static final int HMAC_SECRET_BYTES = 32;
    private static final Duration LIFETIME = Duration.ofMinutes(15);
    private static final long AUTH_VERSION = 0L;

    private final RSAKey signingKey;

    /**
     * Creates the tokens with a new RSA key named {@code keyId}.
     *
     * @param keyId the key's {@code kid}
     * @throws JOSEException when the key can't be generated
     */
    public TestTokens(String keyId) throws JOSEException {
        this.signingKey = new RSAKeyGenerator(RSA_KEY_SIZE).keyID(keyId).generate();
    }

    /**
     * Returns the JWKS with this key's public half.
     *
     * @return the JWKS JSON
     */
    public String jwks() {
        return new JWKSet(signingKey.toPublicJWK()).toString();
    }

    /**
     * Returns the claims of a valid token for {@code userId} at {@code businessId} as owner everywhere, with the
     * fixture names and email, issued now and expiring in 15 minutes.
     *
     * @param userId     the {@code sub}
     * @param businessId the {@code bid}
     * @return the claims, to adjust before signing
     */
    public static JWTClaimsSet.Builder validClaims(UUID userId, UUID businessId) {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(userId.toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(LIFETIME)))
                .claim(CLAIM_BUSINESS_ID, businessId.toString())
                .claim(CLAIM_ACL, Map.of(ALL_LOCATIONS, Role.OWNER.name()))
                .claim(CLAIM_AUTH_VERSION, AUTH_VERSION)
                .claim(StandardClaimNames.GIVEN_NAME, FIRST_NAME)
                .claim(StandardClaimNames.FAMILY_NAME, LAST_NAME)
                .claim(StandardClaimNames.EMAIL, EMAIL);
    }

    /**
     * Signs {@code claims} with this key, RS256.
     *
     * @param claims the claims
     * @return the compact token
     * @throws JOSEException when signing fails
     */
    public String sign(JWTClaimsSet.Builder claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(),
                claims.build());
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }

    /**
     * Signs {@code claims} with a shared secret, HS256, as an attacker who knows no private key might try.
     *
     * @param claims the claims
     * @return the compact token
     * @throws JOSEException when signing fails
     */
    public static String signHs256(JWTClaimsSet.Builder claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
        jwt.sign(new MACSigner(new byte[HMAC_SECRET_BYTES]));
        return jwt.serialize();
    }
}
