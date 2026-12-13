package com.crateo.auth.core.service.impl.session;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.service.session.SelectionTokenService;
import com.crateo.platform.contracts.id.Ids;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * The {@code SelectionTokenService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 *
 * <p>Built by {@code AuthConfiguration}, which keeps its decoder out of the context so it never competes with
 * {@code platform-security}'s {@code JwtDecoder}.
 */
public class SelectionTokenServiceImpl implements SelectionTokenService {

    private static final Logger log = LoggerFactory.getLogger(SelectionTokenServiceImpl.class);

    private final JwtSigner jwtSigner;
    private final JwtDecoder decoder;
    private final Clock clock;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    /**
     * Creates the issuer and checker.
     *
     * @param jwtSigner  the JWT signer
     * @param decoder    a decoder that checks the signature against the published keys, the lifetime, the issuer and
     *                   the selection audience
     * @param clock      the clock that stamps {@code iat} and {@code exp}
     * @param properties the auth settings
     */
    public SelectionTokenServiceImpl(JwtSigner jwtSigner, JwtDecoder decoder, Clock clock,
                                     AuthProperties properties) {
        AuthProperties.Tokens tokens = properties.tokens();
        this.jwtSigner = jwtSigner;
        this.decoder = decoder;
        this.clock = clock;
        this.issuer = tokens.issuer();
        this.audience = tokens.selectionAudience();
        this.ttl = tokens.selectionTtl();
    }

    @Override
    public IssuedToken issue(UUID userId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(Ids.newId().toString())
                .build();
        return new IssuedToken(jwtSigner.sign(claims), expiresAt);
    }

    @Override
    public Optional<UUID> verify(String token) {
        try {
            Jwt jwt = decoder.decode(token);
            return Optional.ofNullable(jwt.getSubject()).map(UUID::fromString);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Refused a selection token: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
