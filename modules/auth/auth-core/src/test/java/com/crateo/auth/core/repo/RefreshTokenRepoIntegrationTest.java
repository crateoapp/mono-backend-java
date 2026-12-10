package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.model.TokenOwner;
import com.crateo.auth.core.util.RefreshTokenCodec;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code RefreshTokenRepo} against the real auth schema: lookup by hash, family revocation and the bounded,
 * oldest-first cleanup of expired rows.
 */
@Tag(INTEGRATION)
class RefreshTokenRepoIntegrationTest {

    private static final String TOKEN = "refresh-token-a";
    private static final String OTHER_TOKEN = "refresh-token-b";
    private static final String THIRD_TOKEN = "refresh-token-c";
    private static final String FOURTH_TOKEN = "refresh-token-d";
    private static final Duration STEP = Duration.ofMinutes(1);
    private static final int CLEANUP_LIMIT = 2;

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final RefreshTokenRepo refreshTokenRepo = moduleDatabase.repository(RefreshTokenRepo.class);

    private final UUID familyId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();

    /**
     * Empties the auth tables and saves the user the tokens belong to ({@code refresh_token.user_id} is a foreign
     * key to {@code app_user}).
     */
    @BeforeEach
    void seedUser() {
        moduleDatabase.deleteAll();
        moduleDatabase.persist(new AppUser(userId, EMAIL, PASSWORD_HASH, NOW));
    }

    /**
     * {@code findByTokenHash} returns the row whose hash matches, with every column as written.
     */
    @Test
    void findByTokenHashReturnsMatchingRow() {
        RefreshToken saved = token(familyId, TOKEN, NOW.plus(REFRESH_TTL));
        moduleDatabase.persist(saved, token(familyId, OTHER_TOKEN, NOW.plus(REFRESH_TTL)));

        RefreshToken found = moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(TOKEN)).orElseThrow());

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getFamilyId()).isEqualTo(familyId);
        assertThat(found.getUserId()).isEqualTo(userId);
        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.owner()).isEqualTo(new TokenOwner(userId, businessId));
        assertThat(found.getTokenHash()).isEqualTo(RefreshTokenCodec.hash(TOKEN));
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getExpiresAt()).isEqualTo(NOW.plus(REFRESH_TTL));
        assertThat(found.getRotatedAt()).isNull();
        assertThat(found.getRevokedAt()).isNull();
    }

    /**
     * {@code findByTokenHash} returns empty for a hash no row has.
     */
    @Test
    void findByTokenHashIsEmptyForUnknownHash() {
        moduleDatabase.persist(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)));

        assertThat(exists(OTHER_TOKEN)).isFalse();
    }

    /**
     * {@code markRotated} on a loaded row is written back when the transaction commits.
     */
    @Test
    void markRotatedIsSaved() {
        moduleDatabase.persist(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)));
        Instant rotatedAt = NOW.plus(STEP);

        moduleDatabase.inTransaction(() -> {
            RefreshToken loaded = refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(TOKEN)).orElseThrow();
            loaded.markRotated(rotatedAt);
            return loaded;
        });

        RefreshToken found = moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(TOKEN)).orElseThrow());
        assertThat(found.getRotatedAt()).isEqualTo(rotatedAt);
        assertThat(found.isRotated()).isTrue();
    }

    /**
     * {@code revokeFamily} revokes only the family's unrevoked rows, returns how many, and keeps an earlier
     * revocation time.
     */
    @Test
    void revokeFamilyRevokesOnlyUnrevokedRowsOfTheFamily() {
        moduleDatabase.persist(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)),
                token(familyId, OTHER_TOKEN, NOW.plus(REFRESH_TTL)),
                token(Ids.newId(), THIRD_TOKEN, NOW.plus(REFRESH_TTL)));
        moduleDatabase.inTransaction(() -> refreshTokenRepo.revokeFamily(familyId, NOW));
        moduleDatabase.persist(token(familyId, FOURTH_TOKEN, NOW.plus(REFRESH_TTL)));
        Instant later = NOW.plus(STEP);

        int revoked = moduleDatabase.inTransaction(() -> refreshTokenRepo.revokeFamily(familyId, later));

        assertThat(revoked).isOne();
        assertThat(revokedAt(TOKEN)).isEqualTo(NOW);
        assertThat(revokedAt(OTHER_TOKEN)).isEqualTo(NOW);
        assertThat(revokedAt(FOURTH_TOKEN)).isEqualTo(later);
        assertThat(revokedAt(THIRD_TOKEN)).isNull();
    }

    /**
     * {@code deleteExpired} deletes at most {@code limit} rows that expired before the cutoff, oldest first, and keeps
     * rows expiring at or after it.
     */
    @Test
    void deleteExpiredDeletesOldestExpiredUpToLimit() {
        moduleDatabase.persist(token(familyId, TOKEN, NOW.minus(STEP.multipliedBy(3))),
                token(familyId, OTHER_TOKEN, NOW.minus(STEP.multipliedBy(2))),
                token(familyId, THIRD_TOKEN, NOW.minus(STEP)),
                token(familyId, FOURTH_TOKEN, NOW));

        int deleted = moduleDatabase.inTransaction(() -> refreshTokenRepo.deleteExpired(NOW, CLEANUP_LIMIT));

        assertThat(deleted).isEqualTo(CLEANUP_LIMIT);
        assertThat(exists(TOKEN)).isFalse();
        assertThat(exists(OTHER_TOKEN)).isFalse();
        assertThat(exists(THIRD_TOKEN)).isTrue();
        assertThat(exists(FOURTH_TOKEN)).isTrue();
    }

    /**
     * Builds a token of {@code family} for the test user and business, created at {@code NOW}.
     *
     * @param family    the family
     * @param raw       the raw token, stored as its hash
     * @param expiresAt when it expires
     * @return the token
     */
    private RefreshToken token(UUID family, String raw, Instant expiresAt) {
        return new RefreshToken(Ids.newId(), family, userId, businessId, RefreshTokenCodec.hash(raw), NOW, expiresAt);
    }

    /**
     * Returns when the token {@code raw} was revoked.
     *
     * @param raw the raw token
     * @return its {@code revokedAt}, or {@code null} while live
     */
    private Instant revokedAt(String raw) {
        return moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(raw)).orElseThrow().getRevokedAt());
    }

    /**
     * Returns whether a row for the token {@code raw} is still there.
     *
     * @param raw the raw token
     * @return {@code true} when the row exists
     */
    private boolean exists(String raw) {
        return moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(RefreshTokenCodec.hash(raw)).isPresent());
    }
}
