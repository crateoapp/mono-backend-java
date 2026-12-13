package com.crateo.auth.core.service.impl.session;

import static com.crateo.auth.core.constant.session.TokenConstants.MSG_ACCESS_OWNER_MISMATCH;
import static com.crateo.platform.security.SecurityConstants.CLAIM_BUSINESS_ID;

import com.crateo.auth.core.component.JwtSigner;
import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.session.IssuedToken;
import com.crateo.auth.core.model.session.Rotation.Rejected;
import com.crateo.auth.core.model.session.Rotation.Rotated;
import com.crateo.auth.core.model.session.Rotation;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.session.RefreshTokenService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.util.Sha256;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * The {@code RefreshTokenService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 *
 * <p>{@code RefreshTokenRepo.findByTokenHash} locks the token's row ({@code SELECT ... FOR UPDATE}) until the
 * transaction ends, so two requests with the same token are handled one after the other: the second sees the token
 * already rotated. Only tokens issued here have a row, so a hash match proves a token genuine; {@code rotate} and
 * {@code revoke} never decode it.
 *
 * <p>Only a token's SHA-256 is stored, never the token. A token is a signed JWT with a fresh {@code jti}, so it can't
 * be guessed and a plain SHA-256 is enough: no salt or slow hash is needed.
 *
 * <p>Built by {@code AuthConfiguration}, which keeps its decoder out of the context so it never competes with
 * {@code platform-security}'s {@code JwtDecoder}.
 */
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenServiceImpl.class);

    private final Clock clock;
    private final JwtDecoder decoder;
    private final JwtSigner jwtSigner;
    private final RefreshTokenRepo refreshTokenRepo;
    private final String issuer;
    private final String audience;
    private final Duration ttl;
    private final Duration reuseGrace;

    /**
     * Creates the service.
     *
     * @param clock            the clock for issue, expiry and rotation times
     * @param decoder          a decoder that checks the signature, the issuer and the refresh audience, not the
     *                         lifetime
     * @param jwtSigner        the JWT signer
     * @param properties       the auth settings, for the issuer, audience, lifetime and reuse grace period
     * @param refreshTokenRepo the refresh-token rows
     */
    public RefreshTokenServiceImpl(
            Clock clock,
            JwtDecoder decoder,
            JwtSigner jwtSigner,
            AuthProperties properties,
            RefreshTokenRepo refreshTokenRepo
    ) {
        AuthProperties.Tokens tokens = properties.tokens();
        this.clock = clock;
        this.decoder = decoder;
        this.jwtSigner = jwtSigner;
        this.refreshTokenRepo = refreshTokenRepo;
        this.issuer = tokens.issuer();
        this.audience = tokens.refreshAudience();
        this.ttl = tokens.refreshTtl();
        this.reuseGrace = tokens.refreshReuseGrace();
    }

    @Override
    @AuthTransactional
    public IssuedToken issue(UUID userId, TenantId tenantId) {
        return store(Ids.newId(), userId, tenantId.value(), clock.instant());
    }

    @Override
    public Optional<TokenOwner> owner(String token) {
        try {
            Jwt jwt = decoder.decode(token);
            String userId = jwt.getSubject();
            String businessId = jwt.getClaimAsString(CLAIM_BUSINESS_ID);
            if (StringUtils.isAnyBlank(userId, businessId)) {
                return Optional.empty();
            }
            //noinspection DataFlowIssue
            return Optional.of(new TokenOwner(UUID.fromString(userId), UUID.fromString(businessId)));
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Refused a refresh token: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    @AuthTransactional
    public Rotation rotate(String token, @Nullable SessionAccess access) {
        Optional<RefreshToken> found = refreshTokenRepo.findByTokenHash(Sha256.digest(token));
        if (found.isEmpty()) {
            return new Rejected(AuditOutcome.TOKEN_UNKNOWN, null);
        }
        RefreshToken current = found.get();
        Instant now = clock.instant();
        Optional<Rejected> refused = refusal(current, now);
        if (refused.isPresent()) {
            return refused.get();
        }
        TokenOwner owner = current.owner();
        if (Objects.isNull(access)) {
            revokeFamily(current, now);
            return new Rejected(AuditOutcome.NO_ACTIVE_MEMBERSHIP, owner);
        }
        if (!owner.equals(new TokenOwner(access.userId(), access.tenantId()))) {
            throw new IllegalArgumentException(
                    String.format(MSG_ACCESS_OWNER_MISMATCH, access.userId(), access.tenantId().value()));
        }
        current.markRotated(now);
        IssuedToken next = store(current.getFamilyId(), owner.userId(), owner.tenantId().value(), now);
        return new Rotated(next, access);
    }

    @Override
    @AuthTransactional
    public Optional<TokenOwner> revoke(String token) {
        Optional<RefreshToken> found = refreshTokenRepo.findByTokenHash(Sha256.digest(token));
        found.ifPresent(current -> revokeFamily(current, clock.instant()));
        return found.map(RefreshToken::owner);
    }

    /**
     * Returns why {@code current} cannot be exchanged at {@code now}, if it cannot: its family is revoked, it was used
     * before (revoking the family when that was after the grace period), or it has expired.
     *
     * @param current the locked token row
     * @param now     the current time
     * @return the refusal, or empty when the token may be exchanged
     */
    private Optional<Rejected> refusal(RefreshToken current, Instant now) {
        if (current.isRevoked()) {
            return Optional.of(new Rejected(AuditOutcome.TOKEN_REVOKED, current.owner()));
        }
        if (current.isRotated()) {
            return Optional.of(reuse(current, now));
        }
        if (current.isExpiredAt(now)) {
            return Optional.of(new Rejected(AuditOutcome.TOKEN_EXPIRED, current.owner()));
        }
        return Optional.empty();
    }

    /**
     * Handles a token used a second time: within the grace period it is a client retry and is only refused; after it
     * the token was copied, so the family is revoked.
     *
     * @param current the locked, already rotated token row
     * @param now     the current time
     * @return the refusal
     */
    private Rejected reuse(RefreshToken current, Instant now) {
        if (current.wasRotatedWithin(reuseGrace, now)) {
            return new Rejected(AuditOutcome.TOKEN_RETRIED, current.owner());
        }
        revokeFamily(current, now);
        log.warn("Refresh token reused after rotation; revoked family {}", current.getFamilyId());
        return new Rejected(AuditOutcome.TOKEN_REUSED, current.owner());
    }

    /**
     * Revokes every token of {@code current}'s family still in force, in the caller's transaction.
     *
     * @param current a token of the family
     * @param now     the revocation time
     */
    private void revokeFamily(RefreshToken current, Instant now) {
        int revoked = refreshTokenRepo.revokeFamily(current.getFamilyId(), now);
        log.debug("Revoked {} refresh tokens of family {}", revoked, current.getFamilyId());
    }

    /**
     * Signs a refresh JWT for {@code userId} in {@code businessId} and stores its hash in {@code familyId}. The token
     * carries {@code iss}, the refresh {@code aud}, {@code sub}, {@code bid}, {@code iat}, {@code exp} (the same as the
     * row's) and a fresh {@code jti}, so no two tokens (and no two hashes) are equal.
     *
     * @param familyId   the family
     * @param userId     the user
     * @param businessId the business the session is for
     * @param now        the issue time
     * @return the token and its expiry
     */
    private IssuedToken store(UUID familyId, UUID userId, UUID businessId, Instant now) {
        Instant expiresAt = now.plus(ttl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(userId.toString())
                .claim(CLAIM_BUSINESS_ID, businessId.toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(Ids.newId().toString())
                .build();
        String token = jwtSigner.sign(claims);
        refreshTokenRepo.save(new RefreshToken(Ids.newId(), familyId, userId, businessId,
                Sha256.digest(token), now, expiresAt));
        return new IssuedToken(token, expiresAt);
    }
}
