package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.TokenConstants.FIELD_CLOCK;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_DECODER;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_PROPERTIES;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_SIGNER;
import static com.crateo.auth.core.constant.TokenConstants.FIELD_TOKEN;
import static com.crateo.auth.core.constant.UserConstants.FIELD_USER_ID;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.service.SelectionTokenService;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.constraints.NotNull;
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
 * Issues and checks business-selection tokens: after a user with several businesses signs in, this short-lived JWT
 * proves the password was already checked, so choosing a business never resends it.
 *
 * <p>Its audience ({@code crateo.auth.tokens.selection-audience}) differs from the API's, and it has no {@code bid}
 * or {@code acl} claims, so {@code platform-security} refuses it as an access token; likewise an access token fails
 * {@code verify}. It is not stored, so it can be used more than once within its lifetime, which only ever leads to
 * tokens for the user's own memberships.
 *
 * <p>Built by {@code AuthConfiguration}, which keeps its decoder out of the context so it never competes with
 * {@code platform-security}'s {@code JwtDecoder}. The constraints, {@code @Validated} and the method documentation
 * live on {@code SelectionTokenService}. The {@code Guards} checks remain for direct calls that bypass the proxy.
 */
public class SelectionTokenServiceImpl implements SelectionTokenService {

    private static final Logger log = LoggerFactory.getLogger(SelectionTokenServiceImpl.class);

    private final JwtSigner signer;
    private final JwtDecoder decoder;
    private final Clock clock;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    /**
     * Creates the issuer and checker.
     *
     * @param signer     the JWT signer
     * @param decoder    a decoder that checks the signature against the published keys, the lifetime, the issuer and
     *                   the selection audience
     * @param clock      the clock that stamps {@code iat} and {@code exp}
     * @param properties the auth settings
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when any
     *                                                             argument is null
     */
    public SelectionTokenServiceImpl(@NotNull JwtSigner signer, @NotNull JwtDecoder decoder, @NotNull Clock clock,
                                     @NotNull AuthProperties properties) {
        Guards.requireNonNull(signer, FIELD_SIGNER);
        Guards.requireNonNull(decoder, FIELD_DECODER);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        Guards.requireNonNull(properties, FIELD_PROPERTIES);
        AuthProperties.Tokens tokens = properties.tokens();
        this.signer = signer;
        this.decoder = decoder;
        this.clock = clock;
        this.issuer = tokens.issuer();
        this.audience = tokens.selectionAudience();
        this.ttl = tokens.selectionTtl();
    }

    @Override
    public IssuedToken issue(UUID userId) {
        Guards.requireNonNull(userId, FIELD_USER_ID);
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
        return new IssuedToken(signer.sign(claims), expiresAt);
    }

    @Override
    public Optional<UUID> verify(String token) {
        Guards.requireNotBlank(token, FIELD_TOKEN);
        try {
            Jwt jwt = decoder.decode(token);
            return Optional.ofNullable(jwt.getSubject()).map(UUID::fromString);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Refused a selection token: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
