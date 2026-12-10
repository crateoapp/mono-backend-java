package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.CLOCK;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.REUSE_GRACE;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.enums.AuditOutcome;
import com.crateo.auth.core.model.IssuedToken;
import com.crateo.auth.core.model.Rotation;
import com.crateo.auth.core.model.Rotation.Rejected;
import com.crateo.auth.core.model.Rotation.Rotated;
import com.crateo.auth.core.model.SessionAccess;
import com.crateo.auth.core.model.TokenOwner;
import com.crateo.auth.core.repo.RefreshTokenRepo;
import com.crateo.auth.core.service.MembershipService;
import com.crateo.auth.core.util.RefreshTokenCodec;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@code RefreshTokenServiceImpl} over a stubbed {@code RefreshTokenRepo} and a fixed clock: issuing,
 * every refusal of a rotation (with or without revoking the family), a successful rotation, and revocation.
 */
class RefreshTokenServiceImplTest {

    private static final String TOKEN = RefreshTokenCodec.newToken();
    private static final Duration ONE_SECOND = Duration.ofSeconds(1);
    private static final int REVOKED_ROWS = 2;

    private final RefreshTokenRepo refreshTokenRepo = mock(RefreshTokenRepo.class);
    private final MembershipService membershipService = mock(MembershipService.class);
    private final RefreshTokenServiceImpl refreshTokenService =
            new RefreshTokenServiceImpl(refreshTokenRepo, membershipService, CLOCK, properties());

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID familyId = Ids.newId();
    private final TenantId tenantId = TenantId.of(businessId);
    private final TokenOwner owner = new TokenOwner(userId, tenantId);

    /**
     * Verifies {@code issue} starts a new family and stores only the token's hash, for the tenant's business, valid
     * for the refresh lifetime.
     */
    @Test
    void issueStoresHashOfNewToken() {
        IssuedToken issued = refreshTokenService.issue(userId, tenantId);

        RefreshToken stored = savedToken();
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(REFRESH_TTL));
        assertThat(stored.getTokenHash()).isEqualTo(RefreshTokenCodec.hash(issued.value()));
        assertThat(stored.owner()).isEqualTo(owner);
        assertThat(stored.getCreatedAt()).isEqualTo(NOW);
        assertThat(stored.getExpiresAt()).isEqualTo(NOW.plus(REFRESH_TTL));
    }

    /**
     * Verifies an unknown token is refused as {@code TOKEN_UNKNOWN}, with no owner.
     */
    @Test
    void rotateRefusesUnknownToken() {
        when(refreshTokenRepo.findByTokenHash(aryEq(RefreshTokenCodec.hash(TOKEN)))).thenReturn(Optional.empty());

        assertThat(refreshTokenService.rotate(TOKEN)).isEqualTo(new Rejected(AuditOutcome.TOKEN_UNKNOWN, null));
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

        assertThat(refreshTokenService.rotate(TOKEN)).isEqualTo(new Rejected(AuditOutcome.TOKEN_REVOKED, owner));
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

        assertThat(refreshTokenService.rotate(TOKEN)).isEqualTo(new Rejected(AuditOutcome.TOKEN_RETRIED, owner));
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

        assertThat(refreshTokenService.rotate(TOKEN)).isEqualTo(new Rejected(AuditOutcome.TOKEN_REUSED, owner));
        verify(refreshTokenRepo).revokeFamily(familyId, NOW);
    }

    /**
     * Verifies a token past its expiry is refused as {@code TOKEN_EXPIRED}.
     */
    @Test
    void rotateRefusesExpiredToken() {
        found(token(NOW));

        assertThat(refreshTokenService.rotate(TOKEN)).isEqualTo(new Rejected(AuditOutcome.TOKEN_EXPIRED, owner));
        verify(refreshTokenRepo, never()).revokeFamily(any(), any());
    }

    /**
     * Verifies a user who lost the membership gets the family revoked and the token refused, without rotating it.
     */
    @Test
    void rotateRevokesFamilyWithoutMembership() {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        found(current);
        when(membershipService.sessionAccess(userId, tenantId)).thenReturn(Optional.empty());

        Rotation rotation = refreshTokenService.rotate(TOKEN);

        assertThat(rotation).isEqualTo(new Rejected(AuditOutcome.NO_ACTIVE_MEMBERSHIP, owner));
        verify(refreshTokenRepo).revokeFamily(familyId, NOW);
        assertThat(current.isRotated()).isFalse();
    }

    /**
     * Verifies a valid token is marked rotated and exchanged for the next token of the same family, with the
     * session's current access.
     */
    @Test
    void rotateIssuesNextTokenInFamily() {
        RefreshToken current = token(NOW.plus(REFRESH_TTL));
        found(current);
        SessionAccess access = new SessionAccess(userId, tenantId, Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION);
        when(membershipService.sessionAccess(userId, tenantId)).thenReturn(Optional.of(access));

        Rotation rotation = refreshTokenService.rotate(TOKEN);

        RefreshToken next = savedToken();
        assertThat(current.getRotatedAt()).isEqualTo(NOW);
        assertThat(next.getFamilyId()).isEqualTo(familyId);
        assertThat(next.owner()).isEqualTo(owner);
        assertThat(rotation).isInstanceOfSatisfying(Rotated.class, rotated -> {
            assertThat(rotated.access()).isEqualTo(access);
            assertThat(next.getTokenHash()).isEqualTo(RefreshTokenCodec.hash(rotated.refresh().value()));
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
        when(refreshTokenRepo.findByTokenHash(aryEq(RefreshTokenCodec.hash(TOKEN)))).thenReturn(Optional.empty());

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
        return new RefreshToken(Ids.newId(), familyId, userId, businessId, RefreshTokenCodec.hash(TOKEN),
                NOW.minus(REFRESH_TTL), expiresAt);
    }

    /**
     * Stubs {@code current} as the row found for {@code TOKEN}'s hash.
     *
     * @param current the row
     */
    private void found(RefreshToken current) {
        when(refreshTokenRepo.findByTokenHash(aryEq(RefreshTokenCodec.hash(TOKEN)))).thenReturn(Optional.of(current));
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
}
