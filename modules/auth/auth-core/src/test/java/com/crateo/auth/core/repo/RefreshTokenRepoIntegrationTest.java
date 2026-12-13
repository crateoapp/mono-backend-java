package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.REFRESH_TTL;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.model.session.TokenOwner;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.util.Sha256;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.PropertyValueException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code RefreshTokenRepo} against the real auth schema: lookup by hash, family and per-user revocation, the
 * bounded, oldest-first cleanup of expired rows, and Hibernate's tenant filter in a tenant scope (and its absence in
 * the system scope).
 */
@Tag(INTEGRATION)
class RefreshTokenRepoIntegrationTest {

    private static final String TOKEN = "refresh-token-a";
    private static final String OTHER_TOKEN = "refresh-token-b";
    private static final String THIRD_TOKEN = "refresh-token-c";
    private static final String FOURTH_TOKEN = "refresh-token-d";
    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final Duration STEP = Duration.ofMinutes(1);
    private static final int CLEANUP_LIMIT = 2;

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final RefreshTokenRepo refreshTokenRepo = moduleDatabase.repository(RefreshTokenRepo.class);

    private final UUID familyId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();

    /**
     * Empties the auth tables and saves the user the tokens belong to ({@code refresh_token.user_id} is a foreign
     * key to {@code app_user}).
     */
    @BeforeEach
    void seedUser() {
        moduleDatabase.deleteAll();
        moduleDatabase.persist(new AppUser(userId, NOW, identity(EMAIL), PASSWORD_HASH));
    }

    /**
     * {@code findByTokenHash} returns the row whose hash matches, with every column as written.
     */
    @Test
    void findByTokenHashReturnsMatchingRow() {
        RefreshToken saved = token(familyId, TOKEN, NOW.plus(REFRESH_TTL));
        moduleDatabase.persist(saved, token(familyId, OTHER_TOKEN, NOW.plus(REFRESH_TTL)));

        RefreshToken found = moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(Sha256.digest(TOKEN)).orElseThrow());

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getFamilyId()).isEqualTo(familyId);
        assertThat(found.getUserId()).isEqualTo(userId);
        assertThat(found.getBusinessId()).isEqualTo(businessId);
        assertThat(found.owner()).isEqualTo(new TokenOwner(userId, businessId));
        assertThat(found.getTokenHash()).isEqualTo(Sha256.digest(TOKEN));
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
            RefreshToken loaded = refreshTokenRepo.findByTokenHash(Sha256.digest(TOKEN)).orElseThrow();
            loaded.markRotated(rotatedAt);
            return loaded;
        });

        RefreshToken found = moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(Sha256.digest(TOKEN)).orElseThrow());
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
        assertThat(revokedAt(TOKEN)).contains(NOW);
        assertThat(revokedAt(OTHER_TOKEN)).contains(NOW);
        assertThat(revokedAt(FOURTH_TOKEN)).contains(later);
        assertThat(revokedAt(THIRD_TOKEN)).isEmpty();
    }

    /**
     * In the system scope, {@code revokeAllOfUser} revokes the user's unrevoked rows in every business, returns how
     * many, keeps an earlier revocation time, and leaves another user's rows alone.
     */
    @Test
    void revokeAllOfUserRevokesEveryBusinessOfTheUser() {
        UUID otherUserId = Ids.newId();
        moduleDatabase.persist(new AppUser(otherUserId, NOW, identity(OTHER_EMAIL), PASSWORD_HASH));
        moduleDatabase.persist(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)),
                new RefreshToken(Ids.newId(), Ids.newId(), userId, otherBusinessId, Sha256.digest(OTHER_TOKEN), NOW,
                        NOW.plus(REFRESH_TTL)),
                new RefreshToken(Ids.newId(), Ids.newId(), otherUserId, businessId, Sha256.digest(THIRD_TOKEN), NOW,
                        NOW.plus(REFRESH_TTL)));
        moduleDatabase.inTransaction(() -> refreshTokenRepo.revokeFamily(familyId, NOW));
        Instant later = NOW.plus(STEP);

        int revoked = moduleDatabase.inTransaction(() -> refreshTokenRepo.revokeAllOfUser(userId, later));

        assertThat(revoked).isOne();
        assertThat(revokedAt(TOKEN)).contains(NOW);
        assertThat(revokedAt(OTHER_TOKEN)).contains(later);
        assertThat(revokedAt(THIRD_TOKEN)).isEmpty();
    }

    /**
     * A row saved through the repository in the system scope keeps its own {@code business_id}, not the system
     * tenant's, as {@code SessionService.start} relies on.
     */
    @Test
    void saveInSystemScopeKeepsRowsBusiness() {
        moduleDatabase.inTransaction(() -> refreshTokenRepo.save(token(familyId, TOKEN, NOW.plus(REFRESH_TTL))));

        RefreshToken found = moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(Sha256.digest(TOKEN)).orElseThrow());
        assertThat(found.getBusinessId()).isEqualTo(businessId);
    }

    /**
     * In a tenant scope, {@code findByTokenHash} finds a row of that business and nothing of another, as a refresh or
     * sign-out does with the business its token names.
     */
    @Test
    void findByTokenHashInTenantScopeSeesOnlyThatBusiness() {
        moduleDatabase.persist(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)));

        boolean ownBusiness = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> refreshTokenRepo.findByTokenHash(Sha256.digest(TOKEN)).isPresent());
        boolean otherBusiness = moduleDatabase.inTransaction(TenantId.of(otherBusinessId),
                () -> refreshTokenRepo.findByTokenHash(Sha256.digest(TOKEN)).isPresent());

        assertThat(ownBusiness).isTrue();
        assertThat(otherBusiness).isFalse();
    }

    /**
     * In a tenant scope, {@code revokeFamily} leaves another business's rows alone, even with the same family ID.
     */
    @Test
    void revokeFamilyInTenantScopeTouchesOnlyThatBusiness() {
        moduleDatabase.persist(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)),
                new RefreshToken(Ids.newId(), familyId, userId, otherBusinessId, Sha256.digest(OTHER_TOKEN), NOW,
                        NOW.plus(REFRESH_TTL)));

        int revoked = moduleDatabase.inTransaction(TenantId.of(businessId),
                () -> refreshTokenRepo.revokeFamily(familyId, NOW));

        assertThat(revoked).isOne();
        assertThat(revokedAt(TOKEN)).contains(NOW);
        assertThat(revokedAt(OTHER_TOKEN)).isEmpty();
    }

    /**
     * In a tenant scope, saving a row for another business is refused by Hibernate instead of being stored.
     */
    @Test
    void saveInTenantScopeRefusesAnotherBusiness() {
        Throwable thrown = catchThrowable(() -> moduleDatabase.inTransaction(TenantId.of(otherBusinessId),
                () -> refreshTokenRepo.save(token(familyId, TOKEN, NOW.plus(REFRESH_TTL)))));

        assertThat(thrown).satisfiesAnyOf(
                e -> assertThat(e).isInstanceOf(PropertyValueException.class),
                e -> assertThat(e).hasRootCauseInstanceOf(PropertyValueException.class));
        assertThat(exists(TOKEN)).isFalse();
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
        return new RefreshToken(Ids.newId(), family, userId, businessId, Sha256.digest(raw), NOW, expiresAt);
    }

    /**
     * Returns when the token {@code raw} was revoked.
     *
     * @param raw the raw token
     * @return its {@code revokedAt}, or empty while live
     */
    private Optional<Instant> revokedAt(String raw) {
        return moduleDatabase.inTransaction(() -> Optional.ofNullable(
                refreshTokenRepo.findByTokenHash(Sha256.digest(raw)).orElseThrow().getRevokedAt()));
    }

    /**
     * Returns whether a row for the token {@code raw} is still there.
     *
     * @param raw the raw token
     * @return {@code true} when the row exists
     */
    private boolean exists(String raw) {
        return moduleDatabase.inTransaction(
                () -> refreshTokenRepo.findByTokenHash(Sha256.digest(raw)).isPresent());
    }
}
