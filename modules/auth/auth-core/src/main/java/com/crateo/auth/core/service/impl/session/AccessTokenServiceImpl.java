package com.crateo.auth.core.service.impl.session;

import static com.crateo.platform.security.SecurityConstants.CLAIM_ACL;
import static com.crateo.platform.security.SecurityConstants.CLAIM_AUTH_VERSION;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.auth.core.service.session.AccessTokenService;
import com.crateo.platform.contracts.id.Ids;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.stereotype.Service;

/**
 * The {@code AccessTokenService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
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
        UserIdentity identity = access.identity();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(access.userId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(Ids.newId().toString())
                .claim(CLAIM_BUSINESS_ID, access.tenantId().toString())
                .claim(CLAIM_ACL, access.acl())
                .claim(CLAIM_AUTH_VERSION, access.authVersion())
                .claim(StandardClaimNames.GIVEN_NAME, identity.firstName())
                .claim(StandardClaimNames.FAMILY_NAME, identity.lastName())
                .claim(StandardClaimNames.EMAIL, identity.email())
                .claims(all -> {
                    if (StringUtils.isNotBlank(identity.otherNames())) {
                        all.put(StandardClaimNames.MIDDLE_NAME, identity.otherNames());
                    }
                })
                .build();
        return new IssuedToken(jwtSigner.sign(claims), expiresAt);
    }
}
