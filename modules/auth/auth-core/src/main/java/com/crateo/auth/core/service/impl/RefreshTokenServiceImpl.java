package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.constant.TokenConstants.MSG_ACCESS_OWNER_MISMATCH;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.Rotation.Rejected;
import com.crateo.auth.core.model.Rotation.Rotated;
import com.crateo.auth.core.model.Rotation;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.model.TokenOwner;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.RefreshTokenService;
import com.crateo.auth.core.util.RefreshTokenCodec;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The {@code RefreshTokenService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 *
 * <p>{@code RefreshTokenRepo.findByTokenHash} locks the token's row ({@code SELECT ... FOR UPDATE}) until the
 * transaction ends, so two requests with the same token are handled one after the other: the second sees the token
 * already rotated. {@code owner} reads without a lock.
 */
@Service
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenServiceImpl.class);

    private final RefreshTokenRepo refreshTokenRepo;
    private final Clock clock;
    private final Duration ttl;
    private final Duration reuseGrace;

    /**
     * Creates the service.
     *
     * @param clock            the clock for issue, expiry and rotation times
     * @param properties       the auth settings, for the token lifetime and reuse grace period
     * @param refreshTokenRepo the refresh-token rows
     */
    public RefreshTokenServiceImpl(Clock clock, AuthProperties properties, RefreshTokenRepo refreshTokenRepo) {
        this.refreshTokenRepo = refreshTokenRepo;
        this.clock = clock;
        this.ttl = properties.tokens().refreshTtl();
        this.reuseGrace = properties.tokens().refreshReuseGrace();
    }

    @Override
    @AuthTransactional
    public IssuedToken issue(UUID userId, TenantId tenantId) {
        return store(Ids.newId(), userId, tenantId.value(), clock.instant());
    }

    @Override
    public Optional<TokenOwner> owner(String token) {
        return refreshTokenRepo.findOwnerByTokenHash(RefreshTokenCodec.hash(token));
    }

    @Override
    @AuthTransactional
    public Rotation rotate(String token, @Nullable SessionAccess access) {
        Optional<RefreshToken> found = refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(token));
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
        requireOwnedBy(access, owner);
        current.markRotated(now);
        IssuedToken next = store(current.getFamilyId(), owner.userId(), owner.tenantId().value(), now);
        return new Rotated(next, access);
    }

    @Override
    @AuthTransactional
    public Optional<TokenOwner> revoke(String token) {
        Optional<RefreshToken> found = refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(token));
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
     * Checks that {@code access} was read for {@code owner}, so a token never rotates into another session's access.
     *
     * @param access the access the caller read
     * @param owner  the locked token's owner
     * @throws IllegalArgumentException when {@code access} is for another user or business
     */
    private static void requireOwnedBy(SessionAccess access, TokenOwner owner) {
        if (!owner.equals(new TokenOwner(access.userId(), access.tenantId()))) {
            throw new IllegalArgumentException(
                    String.format(MSG_ACCESS_OWNER_MISMATCH, access.userId(), access.tenantId().value()));
        }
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
     * Creates a token in {@code familyId}, stores its hash and returns it.
     *
     * @param familyId   the family
     * @param userId     the user
     * @param businessId the business the session is for
     * @param now        the issue time
     * @return the token and its expiry
     */
    private IssuedToken store(UUID familyId, UUID userId, UUID businessId, Instant now) {
        String token = RefreshTokenCodec.newToken();
        Instant expiresAt = now.plus(ttl);
        refreshTokenRepo.save(new RefreshToken(Ids.newId(), familyId, userId, businessId,
                RefreshTokenCodec.hash(token), now, expiresAt));
        return new IssuedToken(token, expiresAt);
    }
}
