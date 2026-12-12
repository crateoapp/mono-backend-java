package com.crateo.verification.core.repo;

import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static com.crateo.verification.core.VerificationTestFixtures.NOW;
import static com.crateo.verification.core.VerificationTestFixtures.TTL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.util.Sha256;
import com.crateo.platform.test.persistence.ModuleDatabase;
import com.crateo.verification.api.enums.VerificationPurpose;
import com.crateo.verification.core.entity.VerificationChallenge;
import com.crateo.verification.core.model.OpenChallenge;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code VerificationChallengeRepo} against the real verification schema; starting the database applies every
 * changeSet, including the {@code user_id} to {@code subject_id} rename, and validates the
 * {@code VerificationChallenge} mapping against the result. Covers the open-challenge lookup, the conditional use
 * (including two concurrent uses of one challenge), replacing a subject's open challenges, the unique token hash, and
 * the batched delete of long-expired rows.
 */
@Tag(INTEGRATION)
class VerificationChallengeRepoIntegrationTest {

    private static final int ONE_ROW = 1;
    private static final int TWO_ROWS = 2;
    private static final int CONCURRENT_CALLS = 2;
    private static final int ROOMY_LIMIT = 10;
    private static final Duration MINUTE = Duration.ofMinutes(1);
    private static final Duration DAY = Duration.ofDays(1);
    private static final Duration TWO_DAYS = Duration.ofDays(2);
    private static final String PURPOSE = VerificationPurpose.EMAIL_VERIFICATION.name();
    /** A purpose no challenge here was issued for, as a password reset's would be. */
    private static final String OTHER_PURPOSE = VerificationPurpose.PASSWORD_RESET.name();
    private static final String TOKEN_FORMAT = "token-%s";

    private final ModuleDatabase moduleDatabase = VerificationDatabase.get();
    private final VerificationChallengeRepo verificationChallengeRepo =
            moduleDatabase.repository(VerificationChallengeRepo.class);
    private final UUID subjectId = Ids.newId();

    /**
     * Empties {@code verification_challenge}, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * Verifies a new challenge reads back with every column intact, open.
     */
    @Test
    void saveRoundTrips() {
        byte[] tokenHash = newTokenHash();
        UUID id = issued(subjectId, NOW, tokenHash);

        VerificationChallenge found = read(id);

        assertThat(found.getPurpose()).isEqualTo(VerificationPurpose.EMAIL_VERIFICATION);
        assertThat(found.getSubjectId()).isEqualTo(subjectId);
        assertThat(found.getTokenHash()).isEqualTo(tokenHash);
        assertThat(found.getExpiresAt()).isEqualTo(NOW.plus(TTL));
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getConsumedAt()).isNull();
        assertThat(found.getRevokedAt()).isNull();
        assertThat(found.isNew()).isFalse();
    }

    /**
     * Verifies {@code findOpen} returns an open challenge's ID, user and expiry by its token hash and purpose.
     */
    @Test
    void findOpenReturnsTheOpenChallenge() {
        byte[] tokenHash = newTokenHash();
        UUID id = issued(subjectId, NOW, tokenHash);

        assertThat(findOpen(NOW, PURPOSE, tokenHash)).contains(new OpenChallenge(id, subjectId, NOW.plus(TTL)));
    }

    /**
     * Verifies {@code findOpen} finds nothing for an unknown hash, another purpose, or a challenge at or past its
     * expiry: a challenge works strictly before {@code expires_at}.
     */
    @Test
    void findOpenSkipsUnknownOtherPurposeAndExpired() {
        byte[] tokenHash = newTokenHash();
        issued(subjectId, NOW, tokenHash);
        Instant expiry = NOW.plus(TTL);

        assertThat(findOpen(NOW, PURPOSE, newTokenHash())).isEmpty();
        assertThat(findOpen(NOW, OTHER_PURPOSE, tokenHash)).isEmpty();
        assertThat(findOpen(expiry, PURPOSE, tokenHash)).isEmpty();
        assertThat(findOpen(expiry.minus(MINUTE), PURPOSE, tokenHash)).isPresent();
    }

    /**
     * Verifies {@code findOpen} finds nothing once the challenge is used, or replaced by a newer one.
     */
    @Test
    void findOpenSkipsUsedAndReplaced() {
        byte[] usedHash = newTokenHash();
        UUID used = issued(subjectId, NOW, usedHash);
        consume(NOW, used);
        UUID otherUser = Ids.newId();
        byte[] replacedHash = newTokenHash();
        issued(otherUser, NOW, replacedHash);
        moduleDatabase.inTransaction(() -> verificationChallengeRepo.revokeOpen(NOW, otherUser, PURPOSE));

        assertThat(findOpen(NOW, PURPOSE, usedHash)).isEmpty();
        assertThat(findOpen(NOW, PURPOSE, replacedHash)).isEmpty();
    }

    /**
     * Verifies {@code consume} uses an open challenge once: it records the time, and a second use changes nothing.
     */
    @Test
    void consumeUsesAChallengeOnce() {
        UUID id = issued(subjectId, NOW, newTokenHash());

        int first = consume(NOW, id);
        int second = consume(NOW, id);

        assertThat(first).isEqualTo(ONE_ROW);
        assertThat(second).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(id).getConsumedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code consume} refuses a challenge at its expiry, and one replaced by a newer one.
     */
    @Test
    void consumeRefusesExpiredAndReplaced() {
        UUID expired = issued(subjectId, NOW, newTokenHash());
        UUID otherUser = Ids.newId();
        UUID replaced = issued(otherUser, NOW, newTokenHash());
        moduleDatabase.inTransaction(() -> verificationChallengeRepo.revokeOpen(NOW, otherUser, PURPOSE));

        assertThat(consume(NOW.plus(TTL), expired)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(consume(NOW, replaced)).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(expired).getConsumedAt()).isNull();
        assertThat(read(replaced).getConsumedAt()).isNull();
    }

    /**
     * Verifies two concurrent uses of one challenge, both started after each saw it open, succeed exactly once: the
     * second update waits on the first's row lock, then finds the challenge used.
     *
     * @throws Exception when a call fails or the barrier breaks
     */
    @Test
    void concurrentConsumeSucceedsOnce() throws Exception {
        byte[] tokenHash = newTokenHash();
        UUID id = issued(subjectId, NOW, tokenHash);
        CyclicBarrier bothFound = new CyclicBarrier(CONCURRENT_CALLS);
        ExecutorService threads = Executors.newFixedThreadPool(CONCURRENT_CALLS);
        try {
            Future<Integer> first = threads.submit(() -> findThenConsume(tokenHash, bothFound));
            Future<Integer> second = threads.submit(() -> findThenConsume(tokenHash, bothFound));

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(ONE_ROW, NO_ROWS_CHANGED);
        } finally {
            threads.shutdownNow();
        }
        assertThat(read(id).getConsumedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies {@code revokeOpen} replaces only the user's open challenges of the purpose, reporting how many: a used
     * one stays used and not replaced, and another user's stays open.
     */
    @Test
    void revokeOpenReplacesOnlyTheUsersOpenChallenges() {
        UUID older = issued(subjectId, NOW.minus(MINUTE), newTokenHash());
        UUID newer = issued(subjectId, NOW, newTokenHash());
        UUID used = issued(subjectId, NOW, newTokenHash());
        consume(NOW, used);
        UUID otherUsers = issued(Ids.newId(), NOW, newTokenHash());

        int replaced = moduleDatabase.inTransaction(() ->
                verificationChallengeRepo.revokeOpen(NOW, subjectId, PURPOSE));
        int otherPurpose = moduleDatabase.inTransaction(() ->
                verificationChallengeRepo.revokeOpen(NOW, Ids.newId(), OTHER_PURPOSE));

        assertThat(replaced).isEqualTo(TWO_ROWS);
        assertThat(otherPurpose).isEqualTo(NO_ROWS_CHANGED);
        assertThat(read(older).getRevokedAt()).isEqualTo(NOW);
        assertThat(read(newer).getRevokedAt()).isEqualTo(NOW);
        assertThat(read(used).getRevokedAt()).isNull();
        assertThat(read(otherUsers).getRevokedAt()).isNull();
    }

    /**
     * Verifies the unique key on {@code token_hash} refuses a second challenge with the same hash, so one token can
     * never match two challenges.
     */
    @Test
    void tokenHashIsUnique() {
        byte[] tokenHash = newTokenHash();
        issued(subjectId, NOW, tokenHash);

        assertThatThrownBy(() -> issued(Ids.newId(), NOW, tokenHash))
                .hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    /**
     * Verifies {@code deleteExpired} deletes, oldest expiry first and up to the limit, only challenges that expired
     * before the cut-off, used or not, and keeps the rest.
     */
    @Test
    void deleteExpiredDeletesOldestExpiredFirst() {
        Instant cutoff = NOW;
        UUID oldest = issued(subjectId, NOW.minus(TTL).minus(TWO_DAYS), newTokenHash());
        UUID older = issued(subjectId, NOW.minus(TTL).minus(DAY), newTokenHash());
        consume(NOW.minus(TWO_DAYS), older);
        UUID atCutoff = issued(subjectId, NOW.minus(TTL), newTokenHash());
        UUID live = issued(subjectId, NOW, newTokenHash());

        int firstBatch = moduleDatabase.inTransaction(() -> verificationChallengeRepo.deleteExpired(cutoff, ONE_ROW));
        boolean oldestGone = exists(oldest);
        int rest = moduleDatabase.inTransaction(() -> verificationChallengeRepo.deleteExpired(cutoff, ROOMY_LIMIT));

        assertThat(firstBatch).isEqualTo(ONE_ROW);
        assertThat(oldestGone).isFalse();
        assertThat(rest).isEqualTo(ONE_ROW);
        assertThat(exists(older)).isFalse();
        assertThat(exists(atCutoff)).isTrue();
        assertThat(exists(live)).isTrue();
    }

    /**
     * Looks up the open challenge for {@code tokenHash}, then waits until the other call has too, then uses it: both
     * calls see it open before either uses it.
     *
     * @param tokenHash the token's hash
     * @param bothFound the barrier both calls meet at between the lookup and the use
     * @return the rows this call's use changed
     * @throws Exception when the barrier breaks
     */
    private int findThenConsume(byte[] tokenHash, CyclicBarrier bothFound) throws Exception {
        OpenChallenge challenge = findOpen(NOW, PURPOSE, tokenHash).orElseThrow();
        bothFound.await();
        return consume(NOW, challenge.id());
    }

    /**
     * Stores an open email-verification challenge for {@code owner} with {@code tokenHash}, created at
     * {@code createdAt} and expiring one TTL later.
     *
     * @param owner     the user
     * @param createdAt the creation time
     * @param tokenHash the token's hash
     * @return its ID
     */
    private UUID issued(UUID owner, Instant createdAt, byte[] tokenHash) {
        UUID id = Ids.newId();
        moduleDatabase.persist(new VerificationChallenge(id, createdAt, owner, createdAt.plus(TTL), tokenHash,
                VerificationPurpose.EMAIL_VERIFICATION));
        return id;
    }

    /**
     * Runs {@code findOpen} in its own transaction.
     *
     * @param now       the time of the lookup
     * @param purpose   the purpose
     * @param tokenHash the token's hash
     * @return the open challenge, if any
     */
    private Optional<OpenChallenge> findOpen(Instant now, String purpose, byte[] tokenHash) {
        return moduleDatabase.inTransaction(() -> verificationChallengeRepo.findOpen(now, purpose, tokenHash));
    }

    /**
     * Runs {@code consume} for {@code id} at {@code now} in its own transaction.
     *
     * @param now the time of the use
     * @param id  the challenge
     * @return the rows changed
     */
    private int consume(Instant now, UUID id) {
        return moduleDatabase.inTransaction(() -> verificationChallengeRepo.consume(now, id));
    }

    /**
     * Reads {@code id} in a new transaction, so it reflects every committed update.
     *
     * @param id the challenge
     * @return the row
     */
    private VerificationChallenge read(UUID id) {
        return moduleDatabase.inTransaction(() -> verificationChallengeRepo.findById(id)).orElseThrow();
    }

    /**
     * Tells whether {@code id} is still stored.
     *
     * @param id the challenge
     * @return {@code true} when the row exists
     */
    private boolean exists(UUID id) {
        return moduleDatabase.inTransaction(() -> verificationChallengeRepo.existsById(id));
    }

    /**
     * Hashes a fresh, unique token.
     *
     * @return the hash
     */
    private static byte[] newTokenHash() {
        return Sha256.digest(String.format(TOKEN_FORMAT, Ids.newId()));
    }
}
