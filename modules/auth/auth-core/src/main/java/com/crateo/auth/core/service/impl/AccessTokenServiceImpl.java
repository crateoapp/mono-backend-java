package com.crateo.auth.core.service.impl;

import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.service.AccessTokenService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.stereotype.Service;

/**
 * Issues access tokens (design doc §8): RS256 JWTs, 15 minutes by default, with the claims
 * {@code platform-security}'s {@code CrateoJwtConverter} reads: {@code sub}, {@code bid}, {@code acl}, {@code av},
 * plus {@code iss}, {@code aud}, {@code iat}, {@code exp} and a unique {@code jti}.
 *
 * <p>The constraints, {@code @Validated} and the method documentation live on {@code AccessTokenService}.
 */
@Service
public class AccessTokenServiceImpl implements AccessTokenService {

    private final JwtSigner jwtSigner;
    private final Clock clock;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    /**
     * Creates the issuer.
     *
     * @param jwtSigner  the JWT signer
     * @param clock      the clock that stamps {@code iat} and {@code exp}
     * @param properties the auth settings
     */
    public AccessTokenServiceImpl(JwtSigner jwtSigner, Clock clock, AuthProperties properties) {
        AuthProperties.Tokens tokens = properties.tokens();
        this.jwtSigner = jwtSigner;
        this.clock = clock;
        this.issuer = tokens.issuer();
        this.audience = tokens.audience();
        this.ttl = tokens.accessTtl();
    }

    @Override
    public IssuedToken issue(SessionAccess access) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(access.userId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(Ids.newId().toString())
                .claim(CLAIM_BUSINESS_ID, access.businessId().toString())
                .claim(CLAIM_ACL, aclClaim(access.acl()))
                .claim(CLAIM_AUTH_VERSION, access.authVersion())
                .build();
        return new IssuedToken(jwtSigner.sign(claims), expiresAt);
    }

    /**
     * Returns {@code acl} as JSON-friendly text: role names keyed by location.
     *
     * @param acl the role per location
     * @return the claim value
     */
    private static Map<String, String> aclClaim(Map<String, Role> acl) {
        return acl.entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey,
                entry -> entry.getValue().name()));
    }
}
